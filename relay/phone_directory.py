"""Room-scoped phone numbers and call routing for the signed MAX relay."""
import json
import re
import secrets
import unicodedata

SCHEMA = """
CREATE TABLE IF NOT EXISTS phone_numbers(
    room TEXT, number TEXT, kind TEXT, owner TEXT,
    PRIMARY KEY(room, number), UNIQUE(room, kind, owner));
CREATE TABLE IF NOT EXISTS phone_organizations(
    room TEXT, id TEXT, name TEXT, leader TEXT, PRIMARY KEY(room, id));
CREATE TABLE IF NOT EXISTS phone_members(
    room TEXT, org TEXT, account TEXT, PRIMARY KEY(room, org, account));
CREATE TABLE IF NOT EXISTS phone_contacts(
    room TEXT, account TEXT, peer TEXT, PRIMARY KEY(room, account, peer));
CREATE TABLE IF NOT EXISTS phone_presence(
    room TEXT, account TEXT, ready INTEGER, seen INTEGER, PRIMARY KEY(room, account));
CREATE TABLE IF NOT EXISTS phone_calls(
    room TEXT, id TEXT, caller TEXT, callee TEXT, accepted INTEGER, expires INTEGER,
    PRIMARY KEY(room, id));
"""
CALL_PREFIX = '[vw-call:1]'


class PhoneError(ValueError):
    pass


def phone_text(value, limit=128, optional=False):
    if not isinstance(value, str):
        raise PhoneError('Введите текст')
    value = value.strip()
    if any(unicodedata.category(c) in ('Cc', 'Cs', 'Zl', 'Zp') for c in value):
        raise PhoneError('Допустима одна строка без управляющих символов')
    if (not value and not optional) or len(value.encode('utf-16-le')) > limit * 2:
        raise PhoneError(f'Введите от 1 до {limit} символов')
    return value


def set_number(db, room, kind, owner, number):
    if not number:
        db.execute('DELETE FROM phone_numbers WHERE room=? AND kind=? AND owner=?', (room, kind, owner))
        return
    assigned = db.execute('SELECT kind,owner FROM phone_numbers WHERE room=? AND number=?', (room, number)).fetchone()
    if assigned and tuple(assigned) != (kind, owner):
        raise PhoneError('Этот номер уже назначен на выбранном сервере')
    db.execute('''INSERT INTO phone_numbers VALUES(?,?,?,?)
                  ON CONFLICT(room,kind,owner) DO UPDATE SET number=excluded.number''',
               (room, number, kind, owner))


def ensure_number(db, room, account):
    if db.execute("SELECT 1 FROM phone_numbers WHERE room=? AND kind='player' AND owner=?",
                  (room, account)).fetchone():
        return
    while True:
        number = str(10_000_000 + secrets.randbelow(90_000_000))
        inserted = db.execute("INSERT INTO phone_numbers VALUES(?,?,'player',?) "
                              "ON CONFLICT(room,number) DO NOTHING", (room, number, account))
        if inserted.rowcount:
            return


def backfill_numbers(db):
    missing = db.execute("""
        SELECT room,account FROM users u WHERE NOT EXISTS (
            SELECT 1 FROM phone_numbers n WHERE n.room=u.room AND n.kind='player' AND n.owner=u.account
        )
        """).fetchall()
    for room, account in missing:
        ensure_number(db, room, account)


def admin_update(db, room, data):
    action = data.get('action')
    if action == 'player':
        owner = str(data.get('account', ''))
        if not db.execute('SELECT 1 FROM users WHERE room=? AND account=?', (room, owner)).fetchone():
            raise PhoneError('Выберите игрока этого сервера')
        set_number(db, room, 'player', owner, phone_text(data.get('number'), optional=True))
        ensure_number(db, room, owner)
        return owner

    org = str(data.get('id', ''))
    if org and not db.execute('SELECT 1 FROM phone_organizations WHERE room=? AND id=?', (room, org)).fetchone():
        raise PhoneError('Организация не найдена')
    if action != 'organization':
        raise PhoneError('Неизвестное действие')
    leader = str(data.get('leader', ''))
    if not db.execute('SELECT 1 FROM users WHERE room=? AND account=?', (room, leader)).fetchone():
        raise PhoneError('Выберите главу на этом сервере')
    name = phone_text(data.get('name'), 60)
    number = phone_text(data.get('number'))
    org = org or secrets.token_hex(12)
    set_number(db, room, 'organization', org, number)
    db.execute('''INSERT INTO phone_organizations VALUES(?,?,?,?)
                  ON CONFLICT(room,id) DO UPDATE SET name=excluded.name,leader=excluded.leader''',
               (room, org, name, leader))
    db.execute('DELETE FROM phone_members WHERE room=? AND org=? AND account=?', (room, org, leader))
    return org


def organizations(db, room, account=None):
    rows = [dict(row) for row in db.execute('''
        SELECT o.id,o.name,o.leader,u.nick AS leaderNick,n.number
        FROM phone_organizations o
        JOIN phone_numbers n ON n.room=o.room AND n.kind='organization' AND n.owner=o.id
        JOIN users u ON u.room=o.room AND u.account=o.leader
        WHERE o.room=? AND (? IS NULL OR o.leader=? OR EXISTS(
            SELECT 1 FROM phone_members m WHERE m.room=o.room AND m.org=o.id AND m.account=?))
        ORDER BY o.name,o.id''', (room, account, account, account))]
    for org in rows:
        if account is None or org['leader'] == account:
            org['members'] = [dict(member) for member in db.execute('''
                SELECT m.account,u.nick FROM phone_members m
                JOIN users u ON u.room=m.room AND u.account=m.account
                WHERE m.room=? AND m.org=? ORDER BY u.nick,m.account''', (room, org['id']))]
    return rows


def admin_view(db, room):
    players = db.execute('''
        SELECT u.account,u.nick,COALESCE(n.number,'') AS number FROM users u
        LEFT JOIN phone_numbers n ON n.room=u.room AND n.kind='player' AND n.owner=u.account
        WHERE u.room=? ORDER BY u.nick,u.account''', (room,))
    return dict(players=[dict(player) for player in players], organizations=organizations(db, room))


def save_contact(db, room, account, data):
    number = phone_text(data.get('number'))
    row = db.execute("SELECT owner FROM phone_numbers WHERE room=? AND number=? AND kind='player'",
                     (room, number)).fetchone()
    if row is None:
        raise PhoneError('Нет игрока с таким номером')
    peer = row['owner']
    if peer == account:
        raise PhoneError('Это твой номер')
    db.execute('INSERT OR IGNORE INTO phone_contacts VALUES(?,?,?)', (room, account, peer))
    return 'Контакт сохранён'


def contact_directory(db, room, account, now):
    numbers = dict(db.execute("""
        SELECT owner,number FROM phone_numbers WHERE room=? AND kind='player' AND
            (owner=? OR owner IN (SELECT peer FROM contacts WHERE room=? AND account=?)
                     OR owner IN (SELECT peer FROM phone_contacts WHERE room=? AND account=?))
        """, (room, account, room, account, room, account)))
    saved = db.execute("""
        SELECT u.account,u.nick,u.seen>? AS online FROM phone_contacts s
        JOIN users u ON u.room=s.room AND u.account=s.peer
        WHERE s.room=? AND s.account=? ORDER BY u.nick,u.account
        """, (now - 15, room, account))
    return dict(number=numbers.pop(account, ''), contactNumbers=numbers,
                savedContacts=[dict(row, online=bool(row['online'])) for row in saved])


def update_members(db, room, account, data):
    org = str(data.get('org', ''))
    if not db.execute('SELECT 1 FROM phone_organizations WHERE room=? AND id=? AND leader=?',
                      (room, org, account)).fetchone():
        raise PhoneError('Состав может менять только глава организации')
    action = data.get('action')
    if action == 'add':
        nick = phone_text(data.get('memberNick'), 32)
        matches = db.execute('SELECT account FROM users WHERE room=? AND nick=? COLLATE NOCASE LIMIT 2',
                             (room, nick)).fetchall()
        if len(matches) != 1:
            raise PhoneError('Игрок с таким ником не найден или ник неоднозначен')
        member = matches[0]['account']
        if member == account:
            raise PhoneError('Глава уже входит в организацию')
        db.execute('INSERT OR IGNORE INTO phone_members VALUES(?,?,?)', (room, org, member))
        return 'Участник добавлен'
    if action == 'remove':
        db.execute('DELETE FROM phone_members WHERE room=? AND org=? AND account=?',
                   (room, org, str(data.get('member', ''))))
        return 'Участник удалён'
    raise PhoneError('Неизвестное действие')


def reserved_signal(body):
    if not body.startswith(CALL_PREFIX):
        return False
    try:
        decoded = json.loads(body[len(CALL_PREFIX):])
        return isinstance(decoded, dict) and 'numbered' in decoded
    except (ValueError, RecursionError):
        return False


def heartbeat(db, room, account, data, now):
    ready = data.get('phoneReady')
    if not isinstance(ready, bool):
        db.execute('DELETE FROM phone_presence WHERE room=? AND account=?', (room, account))
        return
    db.execute('''INSERT INTO phone_presence VALUES(?,?,?,?)
                  ON CONFLICT(room,account) DO UPDATE SET ready=excluded.ready,seen=excluded.seen''',
               (room, account, ready, now))
    if data.get('phoneCall') and not ready:
        db.execute('''UPDATE phone_calls SET expires=? WHERE room=? AND id=? AND accepted=1
                      AND expires>? AND (caller=? OR callee=?)''',
                   (now + 30, room, str(data['phoneCall']), now, account, account))


def call_signal(db, room, sender, recipient, now, **signal):
    signal['numbered'] = True
    db.execute('INSERT INTO messages(room,sender,target,body,at) VALUES(?,?,?,?,?)',
               (room, sender, recipient, CALL_PREFIX + json.dumps(signal, separators=(',', ':')), now))


def dial(db, room, account, data, now):
    number = phone_text(data.get('number'))
    call_id, password = data.get('id'), data.get('password')
    if (not isinstance(call_id, str) or not re.fullmatch(r'[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}', call_id)
            or not isinstance(password, str) or not re.fullmatch('[0-9a-f]{20}', password)):
        raise PhoneError('Некорректный вызов')
    db.execute('DELETE FROM phone_calls WHERE expires<=?', (now,))
    prior = db.execute('SELECT * FROM phone_calls WHERE room=? AND id=?', (room, call_id)).fetchone()
    if prior:
        if prior['caller'] != account:
            raise PhoneError('Некорректный вызов')
        user = db.execute('SELECT nick,uuid FROM users WHERE room=? AND account=?', (room, prior['callee'])).fetchone()
        return dict(id=call_id, peer=prior['callee'], name=user['nick'], uuid=user['uuid'])
    if db.execute('SELECT 1 FROM phone_calls WHERE room=? AND (caller=? OR callee=?)',
                  (room, account, account)).fetchone():
        raise PhoneError('Заверши текущий вызов')
    line = db.execute('SELECT kind,owner FROM phone_numbers WHERE room=? AND number=?', (room, number)).fetchone()
    if not line:
        raise PhoneError('Нет такого номера')
    if line['kind'] == 'player':
        if line['owner'] == account:
            raise PhoneError('Это твой номер')
        candidates = [line['owner']]
    else:
        org = db.execute('SELECT leader FROM phone_organizations WHERE room=? AND id=?',
                         (room, line['owner'])).fetchone()
        candidates = [org['leader'], *(row[0] for row in db.execute(
            'SELECT account FROM phone_members WHERE room=? AND org=? ORDER BY rowid', (room, line['owner'])))]
    for peer in candidates:
        if peer == account:
            continue
        user = db.execute('''
            SELECT u.nick,u.uuid FROM users u JOIN phone_presence p ON p.room=u.room AND p.account=u.account
            WHERE u.room=? AND u.account=? AND p.seen>? AND p.ready=1
              AND NOT EXISTS(SELECT 1 FROM phone_calls c WHERE c.room=u.room AND (c.caller=u.account OR c.callee=u.account))
            ''', (room, peer, now - 15)).fetchone()
        if user:
            caller = db.execute('SELECT nick,uuid FROM users WHERE room=? AND account=?', (room, account)).fetchone()
            db.execute('INSERT INTO phone_calls VALUES(?,?,?,?,0,?)', (room, call_id, account, peer, now + 35))
            call_signal(db, room, account, peer, now, action='invite', id=call_id,
                        password=password, name=caller['nick'], uuid=caller['uuid'])
            return dict(id=call_id, peer=peer, name=user['nick'], uuid=user['uuid'])
    raise PhoneError('Нет свободных абонентов на линии')


def signal(db, room, account, data, now):
    call_id, action = str(data.get('id', '')), data.get('action')
    call = db.execute('SELECT * FROM phone_calls WHERE room=? AND id=? AND expires>?',
                      (room, call_id, now)).fetchone()
    if not call or account not in (call['caller'], call['callee']):
        raise PhoneError('Вызов завершён')
    if action == 'accept' and account == call['callee']:
        if call['accepted']:
            return
        db.execute('UPDATE phone_calls SET accepted=1,expires=? WHERE room=? AND id=?', (now + 30, room, call_id))
    elif action == 'end':
        db.execute('DELETE FROM phone_calls WHERE room=? AND id=?', (room, call_id))
    else:
        raise PhoneError('Некорректное действие для вызова')
    peer = call['callee'] if account == call['caller'] else call['caller']
    call_signal(db, room, account, peer, now, action=action, id=call_id)

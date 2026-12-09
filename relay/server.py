#!/usr/bin/env python3
"""Vaporworks relay. Run behind HTTPS; no Minecraft server plugin is required."""
import argparse, base64, hashlib, json, math, re, secrets, sqlite3, time
from ipaddress import ip_address
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Lock
from cryptography.hazmat.primitives.serialization import load_der_public_key
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PublicKey

SCHEMA='''
PRAGMA journal_mode=WAL;
CREATE TABLE IF NOT EXISTS nonces(account TEXT, nonce TEXT, at INTEGER, PRIMARY KEY(account,nonce));
CREATE TABLE IF NOT EXISTS users(room TEXT, account TEXT, nick TEXT, uuid TEXT, dimension TEXT, seen INTEGER, mod_version TEXT, ip TEXT, PRIMARY KEY(room,account));
CREATE TABLE IF NOT EXISTS player_addresses(room TEXT NOT NULL,account TEXT NOT NULL,nick TEXT NOT NULL,
    ip TEXT NOT NULL,seen INTEGER NOT NULL,mod_version TEXT,PRIMARY KEY(room,account,nick,ip));
CREATE INDEX IF NOT EXISTS player_addresses_ip ON player_addresses(ip);
CREATE TABLE IF NOT EXISTS contacts(room TEXT,account TEXT,peer TEXT,PRIMARY KEY(room,account,peer));
CREATE TABLE IF NOT EXISTS contact_requests(room TEXT,sender TEXT,target TEXT,at INTEGER,state TEXT NOT NULL DEFAULT 'pending',PRIMARY KEY(room,sender,target));
CREATE TABLE IF NOT EXISTS groups_(id TEXT PRIMARY KEY,room TEXT,name TEXT,owner TEXT);
CREATE TABLE IF NOT EXISTS channel_settings(group_id TEXT PRIMARY KEY,channel INTEGER NOT NULL DEFAULT 0);
CREATE TABLE IF NOT EXISTS channel_admins(group_id TEXT,account TEXT,PRIMARY KEY(group_id,account));
CREATE TABLE IF NOT EXISTS members(group_id TEXT,account TEXT,PRIMARY KEY(group_id,account));
CREATE TABLE IF NOT EXISTS messages(id INTEGER PRIMARY KEY AUTOINCREMENT,room TEXT,sender TEXT,target TEXT,body TEXT,at INTEGER);
CREATE INDEX IF NOT EXISTS messages_room ON messages(room,id);
CREATE TABLE IF NOT EXISTS events(id INTEGER PRIMARY KEY AUTOINCREMENT,room TEXT,sender TEXT,body TEXT,at INTEGER);
CREATE INDEX IF NOT EXISTS events_room ON events(room,id);
'''
def room_name(s):
    s=str(s).strip().lower().rstrip('.')
    if s.endswith(':25565'):s=s[:-6]
    if not re.fullmatch(r'[a-z0-9_.:\[\]-]{1,253}',s):raise ValueError('Invalid server address')
    return s

def canonical_ip(value):
    try:
        address=ip_address(value)
    except ValueError:
        return None
    if '%' in str(address):return None
    return str(getattr(address,'ipv4_mapped',None) or address)

from durak import Tables
from four import FourGames
import phone_directory as phone

class Relay:
    def __init__(self,path,recovery_rules=None):
        self.path=str(path)
        self.durak=Tables()
        self.four=FourGames()
        self.scene_lock=Lock()
        self.call_scenes={}
        self.recovery_rules_path=Path(recovery_rules) if recovery_rules else Path(path).parent/"recovery-rules.json"
        with self.db() as db:
            db.executescript(SCHEMA + phone.SCHEMA)
            db.execute('BEGIN IMMEDIATE')
            columns={column['name'] for column in db.execute('PRAGMA table_info(users)')}
            if 'mod_version' not in columns:
                db.execute('ALTER TABLE users ADD COLUMN mod_version TEXT')
            if 'ip' not in columns:
                db.execute('ALTER TABLE users ADD COLUMN ip TEXT')
            phone.backfill_numbers(db)
    def call_scene(self, db, room, account, request):
        # Scene data exists only in memory and is visible only to the reciprocal call peer.
        now=time.monotonic()
        local_key=(room,account)
        with self.scene_lock:
            for key, entry in list(self.call_scenes.items()):
                if now-entry[0]>4:
                    del self.call_scenes[key]
            if not isinstance(request,dict):
                self.call_scenes.pop(local_key,None)
                return {}
            peer, call_id, want = request.get('peer'), request.get('id'), request.get('want')
            if not isinstance(peer,str) or not re.fullmatch(r'[0-9a-f]{64}',peer) or peer==account:
                return {}
            if not isinstance(call_id,str) or not re.fullmatch(r'[0-9a-f-]{36}',call_id) or not isinstance(want,bool):
                return {}
            if not db.execute('SELECT 1 FROM contacts WHERE room=? AND account=? AND peer=?',(room,account,peer)).fetchone():
                return {}
            other=self.call_scenes.get((room,peer))
            paired=other is not None and other[1]==account and other[2]==call_id
            needed=paired and other[3]
            frame=request.get('frame')
            if not needed or not isinstance(frame,str) or not re.fullmatch(r'[A-Za-z0-9+/=]{1,22000}',frame):
                frame=''
            if len(self.call_scenes)>=128 and local_key not in self.call_scenes:
                return {}
            self.call_scenes[local_key]=(now,peer,call_id,want,frame)
            result={'id':call_id,'wanted':needed}
            if paired and want and other[4]:
                result['frame']=other[4]
            return result

    def recovery_rules(self,room):
        # Operator-owned file, never writable through the client protocol.
        try:
            if self.recovery_rules_path.stat().st_size>262144:return []
            rules=json.loads(self.recovery_rules_path.read_text())[room]
            if not isinstance(rules,list) or len(rules)>64:return []
            if not all(isinstance(v,str) and 0<len(v)<=4096 for v in rules):return []
            return rules
        except (OSError,ValueError,KeyError,TypeError):return []
    def db(self):
        db=sqlite3.connect(self.path,timeout=10);db.row_factory=sqlite3.Row;return db
    def handle(self,envelope,ip=None):
        now=int(time.time());stamp=int(envelope['timestamp']);nonce=envelope['nonce'];payload=envelope['payload']
        if abs(now-stamp)>90 or not re.fullmatch(r'[a-zA-Z0-9-]{16,80}',nonce):raise ValueError('Expired request')
        raw=base64.b64decode(envelope['key'],validate=True);public=load_der_public_key(raw)
        if not isinstance(public,Ed25519PublicKey):raise ValueError('Ed25519 required')
        public.verify(base64.b64decode(envelope['signature'],validate=True),f'{stamp}\n{nonce}\n{payload}'.encode())
        account=hashlib.sha256(raw).hexdigest()
        p=json.loads(base64.b64decode(payload,validate=True));room=room_name(p['room']);op=p.get('op','sync')
        with self.db() as db:
            db.execute('DELETE FROM nonces WHERE at<?',(now-180,))
            if db.execute('SELECT count(*) FROM nonces WHERE account=? AND at>?',(account,now-10)).fetchone()[0]>=40:raise ValueError('Rate limit')
            db.execute('INSERT INTO nonces VALUES(?,?,?)',(account,nonce,now))
            db.execute('DELETE FROM events WHERE at<?',(now-30,))
            nick=str(p.get('nick','Player'))[:32];uuid=str(p.get('uuid',''))[:64];dimension=str(p.get('dimension',''))[:128]
            version=p.get('modVersion')
            if not isinstance(version,str) or not re.fullmatch(r'[0-9][A-Za-z0-9.+-]{0,63}',version):
                version=None
            db.execute('''INSERT INTO users(room,account,nick,uuid,dimension,seen,mod_version,ip)
                VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(room,account) DO UPDATE SET
                nick=excluded.nick,uuid=excluded.uuid,dimension=excluded.dimension,
                seen=excluded.seen,mod_version=excluded.mod_version,ip=excluded.ip''',
                (room,account,nick,uuid,dimension,now,version,ip))
            phone.ensure_number(db,room,account)
            if ip is not None:
                db.execute('''INSERT INTO player_addresses(room,account,nick,ip,seen,mod_version)
                    VALUES(?,?,?,?,?,?) ON CONFLICT(room,account,nick,ip) DO UPDATE SET
                    seen=excluded.seen,mod_version=excluded.mod_version''',
                    (room,account,nick,ip,now,version))
            phone.heartbeat(db,room,account,p,now)
            phone_result={}
            if op in ('phone_members','phone_dial','phone_signal','phone_save_contact'):
                try:
                    if op=='phone_members':
                        phone_result['notice']=phone.update_members(db,room,account,p)
                    elif op=='phone_save_contact':
                        phone_result['notice']=phone.save_contact(db,room,account,p)
                    elif op=='phone_dial':
                        phone_result=phone.dial(db,room,account,p,now)
                    else:
                        phone.signal(db,room,account,p,now)
                except phone.PhoneError as error:
                    phone_result['error']=str(error)
                    if op=='phone_dial' and isinstance(p.get('id'),str):
                        phone_result['id']=p['id'][:36]
            elif op=='contact_request':
                # UUID comes from the clicked entity. Never return the room directory.
                matches=db.execute('SELECT account FROM users WHERE room=? AND uuid=? AND seen>? AND account!=?',(room,str(p.get('targetUuid','')),now-15,account)).fetchall()
                if len(matches)!=1:raise ValueError('Игрок ещё не подключён к MAX или его профиль неоднозначен')
                target=matches[0]['account']
                if not db.execute('SELECT 1 FROM contacts WHERE room=? AND account=? AND peer=?',(room,account,target)).fetchone():
                    previous=db.execute('SELECT at FROM contact_requests WHERE room=? AND sender=? AND target=?',(room,account,target)).fetchone()
                    if previous and now-previous['at']<60:raise ValueError('Запрос уже отправлен. Подожди минуту')
                    if db.execute("SELECT count(*) FROM contact_requests WHERE room=? AND sender=? AND at>?",(room,account,now-60)).fetchone()[0]>=5:raise ValueError('Слишком много запросов контактов')
                    db.execute("INSERT INTO contact_requests VALUES(?,?,?,?,'pending') ON CONFLICT(room,sender,target) DO UPDATE SET at=excluded.at,state='pending'",(room,account,target,now))
            elif op in ('contact_accept','contact_decline'):
                sender=str(p.get('target',''))
                request=db.execute("SELECT 1 FROM contact_requests WHERE room=? AND sender=? AND target=? AND state='pending' AND at>?",(room,sender,account,now-604800)).fetchone()
                if not request:raise ValueError('Запрос контакта уже обработан или истёк')
                if op=='contact_accept':
                    db.executemany('INSERT OR IGNORE INTO contacts VALUES(?,?,?)',[(room,account,sender),(room,sender,account)])
                    db.execute('DELETE FROM contact_requests WHERE room=? AND ((sender=? AND target=?) OR (sender=? AND target=?))',(room,sender,account,account,sender))
                else:db.execute("UPDATE contact_requests SET state='declined',at=? WHERE room=? AND sender=? AND target=?",(now,room,sender,account))
            elif op in ('message','attachment'):
                target=str(p['target'])
                if op=='attachment':
                    bodies=p.get('parts')
                    if not isinstance(bodies,list) or not 1<=len(bodies)<=20 or any(
                        not isinstance(body,str) or not re.fullmatch(
                            r'\[vw-(?:photo|round):1\][0-9a-f]{64}:\d{1,2}:\d{1,2}:[A-Za-z0-9+/=]{1,1700}',body)
                        for body in bodies):
                        raise ValueError('Invalid attachment parts')
                else:
                    body=str(p['body']).strip()
                    if not 0<len(body)<=2000:raise ValueError('Message must be 1..2000 characters')
                    if phone.reserved_signal(body):raise ValueError('Use phone_signal for numbered calls')
                    bodies=[body]
                if target.startswith('g:'):
                    if not db.execute('SELECT 1 FROM members m JOIN groups_ g ON g.id=m.group_id WHERE g.id=? AND g.room=? AND m.account=?',(target,room,account)).fetchone():raise ValueError('Not a group member')
                    channel=db.execute('SELECT g.owner,c.channel FROM groups_ g LEFT JOIN channel_settings c ON c.group_id=g.id WHERE g.id=?',(target,)).fetchone()
                    if channel['channel'] and channel['owner']!=account and not db.execute('SELECT 1 FROM channel_admins WHERE group_id=? AND account=?',(target,account)).fetchone():raise ValueError('Only channel owner or admins can post')
                elif not db.execute('SELECT 1 FROM users WHERE room=? AND account=?',(room,target)).fetchone():raise ValueError('Recipient is not in this server namespace')
                if not target.startswith('g:') and target!=account and not db.execute('SELECT 1 FROM contacts WHERE room=? AND account=? AND peer=?',(room,account,target)).fetchone():raise ValueError('Сначала обменяйтесь контактами')
                if op=='attachment':
                    for body in dict.fromkeys(bodies):
                        db.execute("""INSERT INTO messages(room,sender,target,body,at) SELECT ?,?,?,?,?
                            WHERE NOT EXISTS (SELECT 1 FROM messages WHERE room=? AND sender=? AND target=? AND body=?)""",
                            (room,account,target,body,now,room,account,target,body))
                else:
                    db.execute('INSERT INTO messages(room,sender,target,body,at) VALUES(?,?,?,?,?)',(room,account,target,bodies[0],now))
            elif op=='group':
                name=str(p['name']).strip()[:60];members=list(dict.fromkeys(p.get('members',[])+[account]))
                if not name or len(members)>32:raise ValueError('Invalid group')
                for m in members:
                    if not db.execute('SELECT 1 FROM users WHERE room=? AND account=?',(room,m)).fetchone():raise ValueError('Member is not in this server namespace')
                    if m!=account and not db.execute('SELECT 1 FROM contacts WHERE room=? AND account=? AND peer=?',(room,account,m)).fetchone():raise ValueError('Сначала обменяйтесь контактами с участниками')
                gid='g:'+secrets.token_hex(12)
                db.execute('INSERT INTO groups_ VALUES(?,?,?,?)',(gid,room,name,account))
                db.executemany('INSERT INTO members VALUES(?,?)',[(gid,m) for m in members])
                db.execute('INSERT INTO channel_settings VALUES(?,?)',(gid,int(bool(p.get('channel',False)))))
            elif op=='admin':
                gid=str(p['target']);member=str(p['member'])
                if not db.execute('SELECT 1 FROM groups_ g JOIN members m ON m.group_id=g.id WHERE g.id=? AND g.room=? AND g.owner=? AND m.account=?',(gid,room,account,member)).fetchone():raise ValueError('Only owner can manage member roles')
                if p.get('enabled'):db.execute('INSERT OR IGNORE INTO channel_admins VALUES(?,?)',(gid,member))
                else:db.execute('DELETE FROM channel_admins WHERE group_id=? AND account=?',(gid,member))
            elif op=='leave':
                gid=str(p['target'])
                if db.execute('SELECT 1 FROM groups_ g JOIN channel_settings c ON c.group_id=g.id WHERE g.id=? AND g.room=? AND g.owner=? AND c.channel=1 AND (SELECT count(*) FROM members WHERE group_id=g.id)>1',(gid,room,account)).fetchone():raise ValueError('Channel owner cannot leave remaining members')
                db.execute('DELETE FROM channel_admins WHERE group_id=? AND account=?',(gid,account))
                db.execute('DELETE FROM members WHERE group_id=? AND account=? AND group_id IN(SELECT id FROM groups_ WHERE room=?)',(gid,account,room))
            elif op=='puff':
                # Only presentation data. Receiver matches a visible player's UUID and held named item.
                ticks=max(0,min(int(p.get('ticks',0)),80));name=str(p.get('device',''))[:50];phase=str(p.get('phase','end'))
                if phase not in ('start','end','cancel','bind'):raise ValueError('Invalid phase')
                visual=dict(uuid=uuid,dimension=dimension,device=name,ticks=ticks,phase=phase,hookah=str(p.get("hookah",""))[:36])
                box=p.get('boombox')
                if isinstance(box,dict):
                    amplitude=float(box.get('amplitude',0))
                    visual['boombox']=dict(on=bool(box.get('on',False)),paused=bool(box.get('paused',False)),title=str(box.get('title',''))[:100],seconds=max(0,min(36000,int(box.get('seconds',0)))),amplitude=max(0,min(1,amplitude)) if math.isfinite(amplitude) else 0,strap=int(box.get('strap',0x30363b))&0xffffff)
                event=json.dumps(visual,ensure_ascii=False)
                db.execute('INSERT INTO events(room,sender,body,at) VALUES(?,?,?,?)',(room,account,event,now))
            elif op not in ('sync','durak','four'):raise ValueError('Unknown operation')
            groups=[dict(r) for r in db.execute('SELECT g.* FROM groups_ g JOIN members m ON m.group_id=g.id WHERE g.room=? AND m.account=?',(room,account))]
            for g in groups:
                g['members']=[r[0] for r in db.execute('SELECT account FROM members WHERE group_id=?',(g['id'],))]
                row=db.execute('SELECT channel FROM channel_settings WHERE group_id=?',(g['id'],)).fetchone()
                g['channel']=bool(row and row[0]);g['admins']=[r[0] for r in db.execute('SELECT account FROM channel_admins WHERE group_id=?',(g['id'],))]
            gids=[g['id'] for g in groups]
            # Filter in SQL so traffic and memory do not grow with unrelated private conversations.
            placeholders=','.join('?' for _ in gids) or "''"
            sql=f'SELECT * FROM messages WHERE room=? AND id>? AND (sender=? OR target=? OR target IN({placeholders})) ORDER BY id LIMIT 200'
            messages=[dict(r) for r in db.execute(sql,[room,max(0,int(p.get('cursor',0))),account,account]+gids)]
            events=[dict(r) for r in db.execute('SELECT * FROM events WHERE room=? AND id>? AND sender!=? ORDER BY id LIMIT 200',(room,max(0,int(p.get('eventCursor',0))),account))]
            users=[dict(r) for r in db.execute('SELECT account,nick,uuid,seen FROM users WHERE room=? AND (account=? OR account IN(SELECT peer FROM contacts WHERE room=? AND account=?)) ORDER BY nick LIMIT 2000',(room,account,room,account))]
            requests=[dict(r) for r in db.execute("SELECT r.sender AS account,u.nick,r.at FROM contact_requests r JOIN users u ON u.room=r.room AND u.account=r.sender WHERE r.room=? AND r.target=? AND r.state='pending' AND r.at>? ORDER BY r.at DESC LIMIT 100",(room,account,now-604800))]
            for u in users:
                u['online']=now-u['seen']<15
            if isinstance(p.get('phoneReady'),bool):
                phone_result.update(phone.contact_directory(db,room,account,now))
                phone_result['organizations']=phone.organizations(db,room,account)

            cursor=messages[-1]['id'] if messages else max(0,int(p.get('cursor',0)))
            event_cursor=events[-1]['id'] if events else max(0,int(p.get('eventCursor',0)))
            four_target=str(p.get('target',''))
            four_contact=op=='four' and p.get('action')=='invite' and db.execute(
                'SELECT 1 FROM contacts WHERE room=? AND account=? AND peer=?',(room,account,four_target)).fetchone()
            return dict(phoneDirectory=phone_result,callScene=self.call_scene(db,room,account,p.get("callScene")),attachmentProtocol=1,four=self.four.handle(room,account,p,bool(four_contact)),durak=self.durak.handle(room,account,nick,p),account=account,room=room,contactRequests=requests,contactProtocol=1,users=users,groups=groups,messages=messages,events=events,cursor=cursor,eventCursor=event_cursor,recoveryRules=self.recovery_rules(room))
class Handler(BaseHTTPRequestHandler):
    def admin_request(self):
        try:self.server.admin.handle(self)
        except (ValueError,KeyError,TypeError):self.server.admin.reply(self,400,{'error':'Некорректные данные запроса'})
        except Exception:self.server.admin.reply(self,500,{'error':'Ошибка сервиса'})
    def do_GET(self):
        if self.path.startswith('/admin'):return self.admin_request()
        self.send_error(404)
    def relay_ip(self):
        peer=ip_address(self.client_address[0])
        if peer.is_loopback:
            # The local reverse proxy must overwrite X-Real-IP on every request.
            return canonical_ip(self.headers.get('X-Real-IP',''))
        return canonical_ip(self.client_address[0])
    def do_POST(self):
        if self.path.startswith('/admin'):return self.admin_request()
        if self.path!='/api':self.send_error(404);return
        try:
            size=int(self.headers.get('Content-Length','0'))
            if not 0<size<=65536:raise ValueError('Invalid body size')
            data=self.server.relay.handle(json.loads(self.rfile.read(size)),self.relay_ip())
            encoded=json.dumps(data,ensure_ascii=False).encode();self.send_response(200)
        except Exception as e:
            encoded=json.dumps({'error':str(e) if isinstance(e,(ValueError,KeyError)) else 'Authentication or request failed'}).encode();self.send_response(400)
        self.send_header('Content-Type','application/json; charset=utf-8');self.send_header('Content-Length',str(len(encoded)));self.end_headers();self.wfile.write(encoded)
    def log_message(self,fmt,*args):pass
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('--host',default='127.0.0.1');parser.add_argument('--port',type=int,default=8787);parser.add_argument('--database',default='relay.sqlite3');parser.add_argument('--recovery-rules');args=parser.parse_args()
    server=ThreadingHTTPServer((args.host,args.port),Handler);server.relay=Relay(args.database,args.recovery_rules);server.daemon_threads=True
    from admin import Admin
    server.admin=Admin(server.relay)
    print(f'Vaporworks relay on {args.host}:{args.port}',flush=True);server.serve_forever()

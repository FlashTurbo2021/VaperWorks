"""Operator-only web API. No public registration or client-supplied privileges."""
import hashlib, hmac, json, secrets, time, threading, os, re, base64, struct
from pathlib import Path
from http.cookies import SimpleCookie
from urllib.parse import urlsplit, parse_qs
import phone_directory as phone

COOKIE='__Host-vw_admin'
SCHEMA='''CREATE TABLE IF NOT EXISTS admin_audit(id INTEGER PRIMARY KEY,at INTEGER,operator TEXT,action TEXT,room TEXT,detail TEXT);
CREATE TABLE IF NOT EXISTS admin_attempts(ip TEXT,at INTEGER);
CREATE INDEX IF NOT EXISTS admin_attempts_at ON admin_attempts(at);'''

def set_credentials(path,user,password,origin):
    if not 1<=len(user)<=64 or len(password)<16:raise ValueError('Username required; password needs at least 16 characters')
    u=urlsplit(origin)
    if u.scheme!='https' or not u.netloc or u.path not in ('','/'):raise ValueError('HTTPS origin required')
    salt=secrets.token_bytes(16)
    data=dict(user=user,salt=salt.hex(),hash=hashlib.scrypt(password.encode(),salt=salt,n=16384,r=8,p=1).hex(),origin=origin.rstrip('/'))
    path=Path(path);tmp=path.with_suffix('.tmp')
    fd=os.open(tmp,os.O_WRONLY|os.O_CREAT|os.O_TRUNC,0o600)
    with os.fdopen(fd,'w') as f:json.dump(data,f)
    os.chmod(tmp,0o600);os.replace(tmp,path)

class Admin:
    def __init__(self,relay,config=None):
        self.relay=relay;self.config=Path(config) if config else Path(relay.path).parent/'admin.json'
        self.sessions={};self.lock=threading.RLock();self.smoke_times=[]
        with relay.db() as db:db.executescript(SCHEMA)
    def audit(self,user,action,room='',detail=''):
        with self.relay.db() as db:db.execute('INSERT INTO admin_audit(at,operator,action,room,detail) VALUES(?,?,?,?,?)',(int(time.time()),user,action,room,detail[:256]))
    def reply(self,h,status,data,cookie=None,mime='application/json; charset=utf-8'):
        body=data if isinstance(data,bytes) else json.dumps(data,ensure_ascii=False).encode()
        h.send_response(status)
        for k,v in {'Content-Type':mime,'Content-Length':str(len(body)),'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer','X-Frame-Options':'DENY','Cross-Origin-Resource-Policy':'same-origin','Permissions-Policy':'camera=(), microphone=(), geolocation=()','Content-Security-Policy':"default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; img-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'"}.items():h.send_header(k,v)
        if cookie:h.send_header('Set-Cookie',cookie)
        h.end_headers();h.wfile.write(body)
    def handle(self,h):
        path=urlsplit(h.path).path;params=parse_qs(urlsplit(h.path).query)
        if h.command=='GET' and path in ('/admin','/admin/','/admin/app.js','/admin/style.css'):
            name={'/admin/app.js':('app.js','application/javascript'),'/admin/style.css':('style.css','text/css')}.get(path,('index.html','text/html'))
            return self.reply(h,200,(Path(__file__).parent/'web'/name[0]).read_bytes(),mime=name[1]+'; charset=utf-8')
        try:config=json.loads(self.config.read_text())
        except (OSError,ValueError):return self.reply(h,503,{'error':'Панель ещё не настроена оператором'})
        if h.headers.get('Sec-Fetch-Site')=='cross-site':return self.reply(h,403,{'error':'Cross-site request rejected'})
        data={}
        if h.command=='POST':
            if h.headers.get('Origin')!=config['origin']:return self.reply(h,403,{'error':'Origin rejected'})
            size=int(h.headers.get('Content-Length','0'))
            if not 0<size<=65536 or h.headers.get_content_type()!='application/json':return self.reply(h,400,{'error':'JSON required; maximum 64 KB'})
            data=json.loads(h.rfile.read(size))
            if not isinstance(data,dict):raise ValueError('Object required')
        now=time.time()
        if path=='/admin/api/login' and h.command=='POST':
            ip=h.headers.get('X-Real-IP',h.client_address[0])[:128]
            # The service binds loopback; nginx overwrites X-Real-IP.
            with self.lock:
                with self.relay.db() as db:
                    db.execute('DELETE FROM admin_attempts WHERE at<?',(int(now)-600,))
                    count=db.execute('SELECT count(*) FROM admin_attempts WHERE ip=?',(ip,)).fetchone()[0]
                    total=db.execute('SELECT count(*) FROM admin_attempts').fetchone()[0]
                    if count>=6 or total>=100:return self.reply(h,429,{'error':'Слишком много попыток. Повтори через 10 минут.'})
                    db.execute('INSERT INTO admin_attempts VALUES(?,?)',(ip,int(now)))
                password=str(data.get('password',''))
                valid=len(password)<=256 and hmac.compare_digest(hashlib.scrypt(password.encode(),salt=bytes.fromhex(config['salt']),n=16384,r=8,p=1).hex(),config['hash'])
                if not valid or not hmac.compare_digest(str(data.get('user','')),config['user']):
                    self.audit('unknown','login_failed');return self.reply(h,401,{'error':'Неверный логин или пароль'})
                token=secrets.token_urlsafe(32);csrf=secrets.token_urlsafe(32)
                self.sessions={k:v for k,v in self.sessions.items() if v['expires']>now}
                if len(self.sessions)>=32:self.sessions.pop(next(iter(self.sessions)))
                self.sessions[hashlib.sha256(token.encode()).hexdigest()]=dict(user=config['user'],csrf=csrf,expires=now+3600,fingerprint=config['hash'])
                self.audit(config['user'],'login')
                return self.reply(h,200,dict(csrf=csrf,user=config['user']),f'{COOKIE}={token}; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=3600')
        cookie=SimpleCookie();cookie.load(h.headers.get('Cookie',''));token=cookie.get(COOKIE)
        key=hashlib.sha256((token.value if token else '').encode()).hexdigest()
        with self.lock:session=self.sessions.get(key)
        if not session or session['expires']<=now or session['fingerprint']!=config['hash']:return self.reply(h,401,{'error':'Войди в панель'})
        if h.command=='POST' and not hmac.compare_digest(h.headers.get('X-CSRF-Token',''),session['csrf']):return self.reply(h,403,{'error':'CSRF rejected'})
        user=session['user'];op=path.removeprefix('/admin/api/')
        from server import canonical_ip, room_name
        room=room_name(data.get('room',params.get('room',['play.neft.games'])[0]))
        if op=='session' and h.command=='GET':return self.reply(h,200,dict(csrf=session['csrf'],user=user))
        if op=='logout' and h.command=='POST':
            with self.lock:self.sessions.pop(key,None)
            self.audit(user,'logout');return self.reply(h,200,{'ok':True},f'{COOKIE}=; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=0')
        with self.relay.db() as db:
            if op=='rooms' and h.command=='GET':
                rows=[r[0] for r in db.execute('SELECT room FROM users UNION SELECT room FROM messages ORDER BY room')]
                return self.reply(h,200,dict(rooms=rows))
            if op=='phone' and h.command=='GET':
                return self.reply(h,200,phone.admin_view(db,room))
            if op=='phone' and h.command=='POST':
                try:
                    db.execute('BEGIN IMMEDIATE')
                    detail=phone.admin_update(db,room,data)
                    db.execute('INSERT INTO admin_audit(at,operator,action,room,detail) VALUES(?,?,?,?,?)',
                               (int(now),user,'phone_'+data['action'],room,detail))
                    db.commit()
                except phone.PhoneError as error:
                    db.rollback()
                    return self.reply(h,400,{'error':str(error)})
                return self.reply(h,200,{'ok':True,'id':detail})
            if op=='photo' and h.command=='GET':
                digest=params.get('id',[''])[0];sender=params.get('sender',[''])[0];target=params.get('target',[''])[0]
                if not re.fullmatch('[a-f0-9]{64}',digest):return self.reply(h,400,{'error':'Invalid photo'})
                prefix='[vw-photo:1]'+digest+':'
                rows=db.execute('SELECT body FROM messages WHERE room=? AND sender=? AND target=? AND substr(body,1,?)=? LIMIT 200',(room,sender,target,len(prefix),prefix))
                parts={};count=None
                try:
                    for row in rows:
                        index,total,chunk=row[0][len(prefix):].split(':',2);index=int(index);total=int(total)
                        if not 1<=total<=38 or not 0<=index<total or len(chunk)>1700:raise ValueError()
                        if count is not None and count!=total:raise ValueError()
                        count=total
                        if index in parts and parts[index]!=chunk:raise ValueError()
                        parts[index]=chunk
                    if count is None or len(parts)!=count:raise ValueError()
                    raw=base64.b64decode(''.join(parts[i] for i in range(count)),validate=True)
                    if len(raw)>48000 or hashlib.sha256(raw).hexdigest()!=digest:raise ValueError()
                    if raw[:16]!=b'\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR':raise ValueError()
                    w,height=struct.unpack('>II',raw[16:24])
                    if not 0<w<=640 or not 0<height<=640:raise ValueError()
                except (ValueError,IndexError,struct.error):return self.reply(h,404,{'error':'Фото недоступно или ещё загружается'})
                self.audit(user,'photo',room,digest)
                return self.reply(h,200,raw,mime='image/png')
            if op=='players' and h.command=='GET':
                offset=max(0,min(9223372036854775807,int(params.get('offset',['0'])[0])))
                global_view=params.get('scope',[''])[0]=='global'
                search=params.get('q',[''])[0].strip()[:80]
                address=canonical_ip(search)
                if global_view:
                    rows=db.execute('''WITH directory AS (
                        SELECT room,account,nick,uuid,dimension,seen,mod_version,ip,1 AS current FROM users
                        UNION ALL
                        SELECT h.room,h.account,h.nick,NULL,NULL,h.seen,h.mod_version,h.ip,0
                        FROM player_addresses h JOIN users u ON u.room=h.room AND u.account=h.account
                        WHERE h.nick<>u.nick OR h.ip IS NOT u.ip
                    )
                    SELECT * FROM directory
                    WHERE CASE WHEN :ip IS NOT NULL THEN ip=:ip ELSE instr(lower(nick),lower(:q))>0 OR :q='' END
                    ORDER BY seen DESC,room,account,current DESC,nick,ip LIMIT 101 OFFSET :offset''',
                    dict(ip=address,q=search,offset=offset)).fetchall()
                else:
                    rows=db.execute('''SELECT *,1 AS current FROM users WHERE room=?
                        ORDER BY seen DESC,account LIMIT 101 OFFSET ?''',(room,offset)).fetchall()
                rooms=[r[0] for r in db.execute('SELECT DISTINCT room FROM users ORDER BY room LIMIT 500')]
                self.audit(user,'players','*' if global_view else room)
                return self.reply(h,200,dict(rows=[dict(r) for r in rows[:100]],rooms=rooms,
                                            now=int(now),offset=offset,hasMore=len(rows)>100))
            if op=='contacts' and h.command=='POST':
                sender,target,mode=(str(data.get(key,'')) for key in ('sender','target','mode'))
                if sender==target or mode not in ('request','add') or db.execute(
                    'SELECT count(*) FROM users WHERE room=? AND account IN (?,?)',(room,sender,target)).fetchone()[0]!=2:
                    return self.reply(h,400,{'error':'Выберите двух разных игроков одного сервера'})
                if mode=='add':
                    db.executemany('INSERT OR IGNORE INTO contacts VALUES (?,?,?)',
                                  [(room,sender,target),(room,target,sender)])
                    db.execute('DELETE FROM contact_requests WHERE room=? AND ((sender=? AND target=?) OR (sender=? AND target=?))',
                               (room,sender,target,target,sender))
                elif not db.execute('SELECT 1 FROM contacts WHERE room=? AND account=? AND peer=?',
                                    (room,sender,target)).fetchone():
                    db.execute("""INSERT INTO contact_requests VALUES(?,?,?,?,'pending')
                                  ON CONFLICT(room,sender,target) DO UPDATE SET at=excluded.at,state='pending'""",
                               (room,sender,target,int(now)))
                db.execute('INSERT INTO admin_audit(at,operator,action,room,detail) VALUES(?,?,?,?,?)',
                           (int(now),user,'contacts_'+mode,room,sender+' → '+target))
                db.commit()
                return self.reply(h,200,{'ok':True})
            if op=='messages' and h.command=='GET':
                before=max(0,int(params.get('before',['9223372036854775807'])[0]));search=params.get('q',[''])[0][:200];account=params.get('account',[''])[0][:100]
                rows=[dict(r) for r in db.execute('''SELECT m.*,COALESCE(u.nick,m.sender) AS nick,COALESCE(g.name,t.nick,m.target) AS recipient FROM messages m LEFT JOIN users u ON u.room=m.room AND u.account=m.sender LEFT JOIN users t ON t.room=m.room AND t.account=m.target LEFT JOIN groups_ g ON g.room=m.room AND g.id=m.target WHERE m.room=? AND m.id<? AND instr(m.body,?)>0 AND (?='' OR m.sender=? OR m.target=? OR m.target IN(SELECT group_id FROM members WHERE account=?)) ORDER BY m.id DESC LIMIT 100''',(room,before,search,account,account,account,account))]
                self.audit(user,'messages',room,account);return self.reply(h,200,dict(rows=rows))
            if op=='groups' and h.command=='GET':
                rows=[dict(r) for r in db.execute('SELECT g.*,count(m.account) AS members FROM groups_ g LEFT JOIN members m ON g.id=m.group_id WHERE g.room=? GROUP BY g.id LIMIT 500',(room,))]
                self.audit(user,'groups',room);return self.reply(h,200,dict(rows=rows))
            if op=='audit' and h.command=='GET':return self.reply(h,200,dict(rows=[dict(r) for r in db.execute('SELECT * FROM admin_audit ORDER BY id DESC LIMIT 100')]))
            if op=='smoke' and h.command=='POST':
                import uuid
                account=str(data['account']);shape=str(data['shape']);color=str(data['color'])
                if shape not in ('cloud','ring','heart','spiral','drawing') or not __import__('re').fullmatch(r'#[0-9a-fA-F]{6}',color):raise ValueError('Invalid shape/color')
                points=[]
                if shape=='drawing':
                    import math
                    points=data.get('points')
                    if not isinstance(points,list) or not 2<=len(points)<=128:raise ValueError('Нарисуй форму: 2–128 точек')
                    for point in points:
                        if not isinstance(point,list) or len(point)!=2 or any(type(v) not in (int,float) or not math.isfinite(v) or abs(v)>1 for v in point):raise ValueError('Invalid drawing coordinates')
                duration=int(data.get('duration',3));scale=float(data.get('scale',1))
                if not 1<=duration<=10 or not 0.3<=scale<=2:raise ValueError('Invalid duration/size')
                player=db.execute('SELECT * FROM users WHERE room=? AND account=? AND seen>?',(room,account,int(now)-15)).fetchone()
                if not player:raise ValueError('Игрок не в сети в выбранном сервере')
                uuid.UUID(player['uuid'])
                with self.lock:
                    self.smoke_times=[t for t in self.smoke_times if t>now-10]
                    if len(self.smoke_times)>=5:return self.reply(h,429,{'error':'Не больше 5 эффектов за 10 секунд'})
                    self.smoke_times.append(now)
                body=json.dumps(dict(kind='admin_smoke',uuid=player['uuid'],dimension=player['dimension'],shape=shape,color=int(color[1:],16),duration=duration,scale=scale,points=points))
                db.execute('INSERT INTO events(room,sender,body,at) VALUES(?,?,?,?)',(room,'admin',body,int(now)))
                db.commit()
                self.audit(user,'smoke',room,player['uuid']+' '+shape+' '+color)
                return self.reply(h,200,{'ok':True})
        if op=='rules':
            if h.command=='GET':return self.reply(h,200,dict(rules=self.relay.recovery_rules(room)))
            if h.command=='POST':
                rules=data.get('rules')
                if not isinstance(rules,list) or len(rules)>64 or not all(isinstance(v,str) and 0<len(v)<=4096 and v.strip().startswith('{') and v.strip().endswith('}') and v.strip()!='{}' for v in rules):raise ValueError('Нужен список до 64 непустых SNBT-шаблонов')
                with self.lock:
                    path=self.relay.recovery_rules_path
                    try:all_rules=json.loads(path.read_text())
                    except FileNotFoundError:all_rules={}
                    all_rules[room]=rules
                    raw=json.dumps(all_rules,ensure_ascii=False,indent=2)
                    if len(raw.encode())>262144:raise ValueError('Список слишком большой')
                    temp=path.with_suffix('.tmp');fd=os.open(temp,os.O_WRONLY|os.O_CREAT|os.O_TRUNC,0o600)
                    with os.fdopen(fd,'w') as f:f.write(raw)
                    os.replace(temp,path)
                self.audit(user,'rules',room,str(len(rules)));return self.reply(h,200,{'ok':True})
        return self.reply(h,404,{'error':'Not found'})

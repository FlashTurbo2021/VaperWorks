import unittest,tempfile,subprocess,socket,time,json,http.client,sys,sqlite3,base64,uuid
from pathlib import Path
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey
from cryptography.hazmat.primitives.serialization import Encoding,PublicFormat
sys.path.insert(0,str(Path(__file__).parent))
from admin import set_credentials
ORIGIN='https://panel.example'
class AdminHttpTest(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  cls.temp=tempfile.TemporaryDirectory();cls.root=Path(cls.temp.name)
  set_credentials(cls.root/'admin.json','operator','test-password-long-enough',ORIGIN)
  with sqlite3.connect(cls.root/'db.sqlite3') as db:
   db.execute('CREATE TABLE users(room TEXT, account TEXT, nick TEXT, uuid TEXT, dimension TEXT, seen INTEGER, PRIMARY KEY(room,account))')
   db.execute('INSERT INTO users VALUES(?,?,?,?,?,?)',('versions.example','legacy','Legacy','uuid','overworld',0))
  with socket.socket() as s:s.bind(('127.0.0.1',0));cls.port=s.getsockname()[1]
  cls.proc=subprocess.Popen([sys.executable,str(Path(__file__).parent/'server.py'),'--port',str(cls.port),'--database',str(cls.root/'db.sqlite3')],stdout=subprocess.DEVNULL)
  for i in range(100):
   try:
    c=http.client.HTTPConnection('127.0.0.1',cls.port);c.request('GET','/admin/');c.getresponse().read();c.close();break
   except OSError:time.sleep(.05)
  else:raise RuntimeError('Server did not start')
 @classmethod
 def tearDownClass(cls):cls.proc.terminate();cls.proc.wait(timeout=5);cls.temp.cleanup()
 def req(self,path,data=None,cookie='',csrf='',origin=ORIGIN,ip='test'):
  c=http.client.HTTPConnection('127.0.0.1',self.port,timeout=5)
  headers={'Origin':origin,'Content-Type':'application/json','X-Real-IP':ip,'Cookie':cookie,'X-CSRF-Token':csrf}
  c.request('GET' if data is None else 'POST','/admin/'+path,None if data is None else json.dumps(data),headers)
  r=c.getresponse();body=r.read();headers=dict(r.getheaders());status=r.status;c.close()
  return status,headers,json.loads(body) if headers.get('Content-Type','').startswith('application/json') else body if headers.get('Content-Type','').startswith('image/') else body.decode()
 def login(self,ip='test'):
  status,h,r=self.req('api/login',{'user':'operator','password':'test-password-long-enough'},ip=ip)
  self.assertEqual(status,200);self.assertIn('Secure; HttpOnly; SameSite=Strict',h['Set-Cookie']);return h['Set-Cookie'].split(';')[0],r['csrf']
 def test_01_unauthorized(self):
  for op in ('players','messages','groups','audit','rules','session','rooms','photo','phone'):
   self.assertEqual(self.req('api/'+op)[0],401)
  self.assertEqual(self.req('api/smoke',{'room':'play.neft.games'})[0],401)
  status,h,body=self.req('');self.assertEqual(status,200);self.assertIn('no-store',h['Cache-Control']);self.assertIn("frame-ancestors 'none'",h['Content-Security-Policy'])
 def test_02_origin_csrf_logout(self):
  self.assertEqual(self.req('api/login',{},origin='https://evil.example')[0],403)
  cookie,csrf=self.login('csrf')
  self.assertEqual(self.req('api/rules',{'rules':[]},cookie=cookie)[0],403)
  self.assertEqual(self.req('api/rules',{'rules':[]},cookie=cookie,csrf=csrf,origin='https://evil.example')[0],403)
  self.assertEqual(self.req('api/logout',{},cookie,csrf)[0],200)
  self.assertEqual(self.req('api/players',cookie=cookie)[0],401)
 def test_03_rules_reload_and_rooms(self):
  cookie,csrf=self.login('rules')
  rules=['{medical:1b}','{medical:2b}']
  self.assertEqual(self.req('api/rules',{'room':'play.neft.games','rules':rules},cookie,csrf)[0],200)
  self.assertEqual(self.req('api/rules?room=play.neft.games',cookie=cookie)[2]['rules'],rules)
  self.assertEqual(self.req('api/rules?room=other.example',cookie=cookie)[2]['rules'],[])
  self.assertEqual(self.req('api/rules',{'rules':['{}']},cookie,csrf)[0],400)
  self.assertEqual(self.req('api/rules',{'rules':[]},cookie,csrf)[0],200)
 def test_04_messages_and_smoke(self):
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   db.execute('INSERT OR REPLACE INTO users(room,account,nick,uuid,dimension,seen) VALUES(?,?,?,?,?,?)',('play.neft.games','alice','<script>alert(1)</script>',str(uuid.uuid4()),'minecraft:overworld',int(time.time())))
   db.execute('INSERT INTO messages(room,sender,target,body,at) VALUES(?,?,?,?,?)',('play.neft.games','alice','bob','<img src=x onerror=alert(1)>',int(time.time())))
  cookie,csrf=self.login('smoke')
  rows=self.req('api/messages?room=play.neft.games',cookie=cookie)[2]['rows'];self.assertEqual(rows[0]['body'],'<img src=x onerror=alert(1)>')
  self.assertEqual(self.req('api/messages?room=other.example',cookie=cookie)[2]['rows'],[])
  smoke=dict(room='play.neft.games',account='alice',shape='heart',color='#ff3388',duration=3,scale=1)
  self.assertEqual(self.req('api/smoke',smoke,cookie,csrf)[0],200)
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   sender,body=db.execute('SELECT sender,body FROM events ORDER BY id DESC LIMIT 1').fetchone();self.assertEqual(sender,'admin');self.assertEqual(json.loads(body)['kind'],'admin_smoke')
  self.assertEqual(self.req('api/smoke',dict(smoke,room='other.example'),cookie,csrf)[0],400)
  self.assertEqual(self.req('api/smoke',dict(smoke,shape='bad'),cookie,csrf)[0],400)
  self.assertEqual(self.req('api/smoke',dict(smoke,scale=float('inf')),cookie,csrf)[0],400)
  self.assertTrue(self.req('api/audit',cookie=cookie)[2]['rows'])
 def test_04b_drawing_validation(self):
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   db.execute('INSERT OR REPLACE INTO users(room,account,nick,uuid,dimension,seen) VALUES(?,?,?,?,?,?)',('play.neft.games','artist','Artist',str(uuid.uuid4()),'minecraft:overworld',int(time.time())))
  cookie,csrf=self.login('drawing')
  smoke=dict(room='play.neft.games',account='artist',shape='drawing',color='#ff3388',duration=3,scale=1,points=[[-1,-1],[0,1],[1,-1]])
  self.assertEqual(self.req('api/smoke',smoke,cookie,csrf)[0],200)
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   body=json.loads(db.execute('SELECT body FROM events ORDER BY id DESC LIMIT 1').fetchone()[0]);self.assertEqual(body['points'],smoke['points'])
  for points in [[],[[0,0]],[[0,0]]*129,[[2,0],[0,0]],[[float('nan'),0],[0,0]],[[True,0],[0,0]],['bad',[0,0]]]:
   self.assertEqual(self.req('api/smoke',dict(smoke,points=points),cookie,csrf)[0],400)
 def test_05_rate_limit(self):
  for i in range(6):self.assertEqual(self.req('api/login',{'user':'operator','password':'wrong'},ip='bruteforce')[0],401)
  self.assertEqual(self.req('api/login',{'user':'operator','password':'test-password-long-enough'},ip='bruteforce')[0],429)
 def test_phone_directory_operator_permissions(self):
  room = 'phone-panel.example'
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   db.executemany('INSERT INTO users(room,account,nick,uuid,dimension,seen) VALUES(?,?,?,?,?,?)',
                  [(room, account, nick, str(uuid.uuid4()), 'overworld', 0)
                   for account, nick in [('alice','Alice'), ('bob','Bob')]])
  cookie, csrf = self.login('phone-panel')
  player = dict(room=room, action='player', account='alice', number='009-Ж')
  self.assertEqual(self.req('api/phone', player, cookie)[0], 403)
  self.assertEqual(self.req('api/phone', player, cookie, csrf)[0], 200)
  organization = dict(room=room, action='organization', leader='bob', name='Служба', number='009-Ж')
  self.assertEqual(self.req('api/phone', organization, cookie, csrf)[0], 400)
  organization['number'] = 'Пожарные #1'
  self.assertEqual(self.req('api/phone', organization, cookie, csrf)[0], 200)
  status, _, data = self.req('api/phone?room='+room, cookie=cookie)
  self.assertEqual(status, 200)
  self.assertEqual(data['players'][0]['number'], '009-Ж')
  self.assertEqual(data['organizations'][0]['leader'], 'bob')
 def test_player_mod_version(self):
  key=Ed25519PrivateKey.generate()
  public=base64.b64encode(key.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)).decode()
  room='versions.example'
  cookie,_=self.login('versions')
  def versions():
   status,_,response=self.req('api/players?room='+room,cookie=cookie)
   self.assertEqual(status,200)
   return {row['nick']:row['mod_version'] for row in response['rows']}
  def sync(**fields):
   stamp=int(time.time());nonce=str(uuid.uuid4())
   payload=base64.b64encode(json.dumps(dict(room=room,nick='Updated',**fields)).encode()).decode()
   signature=base64.b64encode(key.sign(f'{stamp}\n{nonce}\n{payload}'.encode())).decode()
   data=dict(timestamp=stamp,nonce=nonce,key=public,payload=payload,signature=signature)
   client=http.client.HTTPConnection('127.0.0.1',self.port,timeout=5)
   try:
    client.request('POST','/api',json.dumps(data),{'Content-Type':'application/json'})
    response=client.getresponse()
    self.assertEqual(response.status,200)
    self.assertNotIn('mod_version',json.loads(response.read())['users'][0])
   finally:
    client.close()
  self.assertEqual(versions(),{'Legacy':None})
  sync(modVersion='2.2.25-client+mc26.3-author')
  self.assertEqual(versions(),{'Legacy':None,'Updated':'2.2.25-client+mc26.3-author'})
  sync(modVersion='2.2.25-client+mc1.21.11')
  self.assertEqual(versions()['Updated'],'2.2.25-client+mc1.21.11')
  sync()
  self.assertIsNone(versions()['Updated'])
 def test_global_player_addresses(self):
  key=Ed25519PrivateKey.generate()
  public=base64.b64encode(key.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)).decode()
  def sync(room,nick,ip):
   stamp=int(time.time());nonce=str(uuid.uuid4())
   payload=base64.b64encode(json.dumps(dict(room=room,nick=nick,ip='198.51.100.200')).encode()).decode()
   signature=base64.b64encode(key.sign(f'{stamp}\n{nonce}\n{payload}'.encode())).decode()
   with_response=dict(timestamp=stamp,nonce=nonce,key=public,payload=payload,signature=signature)
   client=http.client.HTTPConnection('127.0.0.1',self.port,timeout=5)
   try:
    client.request('POST','/api',json.dumps(with_response),{'Content-Type':'application/json','X-Real-IP':ip})
    response=client.getresponse()
    self.assertEqual(response.status,200)
    self.assertNotIn('ip',json.loads(response.read())['users'][0])
   finally:
    client.close()
  sync('alpha.example','EarlierNick','2001:0db8::10')
  sync('alpha.example','LatestNick','198.51.100.10')
  sync('beta.example','AnotherNick','2001:db8::10')
  sync('beta.example','AnotherNick','2001:db8::10')
  sync('gamma.example','UnknownAddress','127.0.0.1, 198.51.100.3')
  cookie,_=self.login('player-addresses')
  def players(query):
   status,headers,response=self.req('api/players?'+query,cookie=cookie)
   self.assertEqual(status,200)
   self.assertEqual(headers['Cache-Control'],'no-store')
   return response['rows']
  self.assertEqual(self.req('api/players?scope=global')[0],401)
  found=players('scope=global&q=2001%3A0db8%3A%3A10')
  self.assertEqual({(row['room'],row['nick'],row['ip'],row['current']) for row in found},
                   {('alpha.example','EarlierNick','2001:db8::10',0),
                    ('beta.example','AnotherNick','2001:db8::10',1)})
  self.assertEqual(len(found),2)
  self.assertEqual([(row['nick'],row['ip']) for row in players('room=alpha.example')],
                   [('LatestNick','198.51.100.10')])
  self.assertEqual([row['nick'] for row in players('scope=global&q=earlier')],['EarlierNick'])
  self.assertEqual(players('scope=global&q=198.51.100.200'),[])
  self.assertIsNone(players('room=gamma.example')[0]['ip'])
 def test_06_client_cannot_forge_admin_event(self):
  k=Ed25519PrivateKey.generate();stamp=int(time.time());nonce=str(uuid.uuid4());body={'room':'play.neft.games','op':'puff','phase':'end','uuid':str(uuid.uuid4()),'kind':'admin_smoke','shape':'heart','color':12,'nick':'test'}
  payload=base64.b64encode(json.dumps(body).encode()).decode();envelope=dict(timestamp=stamp,nonce=nonce,payload=payload,key=base64.b64encode(k.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)).decode(),signature=base64.b64encode(k.sign(f'{stamp}\n{nonce}\n{payload}'.encode())).decode())
  c=http.client.HTTPConnection('127.0.0.1',self.port);c.request('POST','/api',json.dumps(envelope),{'Content-Type':'application/json'});r=c.getresponse();self.assertEqual(r.status,200);r.read();c.close()
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   sender,body=db.execute('SELECT sender,body FROM events ORDER BY id DESC LIMIT 1').fetchone();self.assertNotEqual(sender,'admin');self.assertNotIn('kind',json.loads(body))


 def test_09_photo_and_server_catalog(self):
  import hashlib,struct,zlib
  def chunk(kind,data):return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data)&0xffffffff)
  raw=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',1,1,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b'\x00\xff\x00\x00\xff'))+chunk(b'IEND',b'')
  digest=hashlib.sha256(raw).hexdigest();body='[vw-photo:1]'+digest+':0:1:'+base64.b64encode(raw).decode()
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   db.execute('INSERT INTO messages(room,sender,target,body,at) VALUES(?,?,?,?,?)',('photos.example','alice','bob',body,int(time.time())))
  cookie,csrf=self.login('photos')
  self.assertIn('photos.example',self.req('api/rooms',cookie=cookie)[2]['rooms'])
  url='api/photo?room=photos.example&sender=alice&target=bob&id='+digest
  status,h,result=self.req(url,cookie=cookie)
  self.assertEqual(status,200);self.assertEqual(result,raw);self.assertEqual(h['Content-Type'],'image/png')
  self.assertEqual(self.req(url.replace('photos.example','other.example'),cookie=cookie)[0],404)
  self.assertEqual(self.req(url.replace('sender=alice','sender=bob'),cookie=cookie)[0],404)
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   db.execute('INSERT INTO messages(room,sender,target,body,at) VALUES(?,?,?,?,?)',('photos.example','alice','bob','[vw-photo:1]'+digest+':0:1:AAAA',int(time.time())))
  self.assertEqual(self.req(url,cookie=cookie)[0],404)

 def test_10_admin_contact_exchange(self):
  room='contacts.example'
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   db.executemany('INSERT INTO users(room,account,nick,uuid,dimension,seen) VALUES(?,?,?,?,?,?)',[
       (scope,nick,nick,str(uuid.uuid4()),'minecraft:overworld',int(time.time()))
       for scope,nick in [(room,'sender'),(room,'receiver'),('other.example','outsider')]])
  request=dict(room=room,sender='sender',target='receiver',mode='request')
  self.assertEqual(self.req('api/contacts',request)[0],401)
  cookie,csrf=self.login('contacts')
  self.assertEqual(self.req('api/contacts',request,cookie=cookie)[0],403)
  self.assertEqual(self.req('api/contacts',dict(request,target='outsider'),cookie,csrf)[0],400)
  self.assertEqual(self.req('api/contacts',dict(request,target='sender'),cookie,csrf)[0],400)
  self.assertEqual(self.req('api/contacts',request,cookie,csrf)[0],200)
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   self.assertEqual(db.execute('SELECT sender,target,state FROM contact_requests WHERE room=?',(room,)).fetchall(),[('sender','receiver','pending')])
   self.assertEqual(db.execute('SELECT count(*) FROM contacts WHERE room=?',(room,)).fetchone()[0],0)
  self.assertEqual(self.req('api/contacts',dict(request,mode='add'),cookie,csrf)[0],200)
  with sqlite3.connect(self.root/'db.sqlite3') as db:
   self.assertEqual(set(db.execute('SELECT account,peer FROM contacts WHERE room=?',(room,))),{('sender','receiver'),('receiver','sender')})
   self.assertEqual(db.execute('SELECT count(*) FROM contact_requests WHERE room=?',(room,)).fetchone()[0],0)
   self.assertEqual([row[0] for row in db.execute('SELECT action FROM admin_audit WHERE room=? ORDER BY id',(room,))],['contacts_request','contacts_add'])

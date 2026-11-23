import base64,hashlib,json,secrets,tempfile,time,unittest
from pathlib import Path
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey
from cryptography.hazmat.primitives.serialization import Encoding,PublicFormat
from server import Relay
class ContactTests(unittest.TestCase):
 def setUp(self):
  self.temp=tempfile.TemporaryDirectory();self.path=Path(self.temp.name)/'db.sqlite3';self.relay=Relay(self.path)
  self.keys={n:Ed25519PrivateKey.generate() for n in ('a','b','c')}
  self.ids={n:hashlib.sha256(k.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)).hexdigest() for n,k in self.keys.items()}
  for n in self.keys:self.req(n)
 def tearDown(self):self.temp.cleanup()
 def req(self,n,op='sync',room='server.example',**kw):
  key=self.keys[n];stamp=int(time.time());nonce=secrets.token_hex(12)
  p=base64.b64encode(json.dumps(dict(room=room,op=op,nick=n,uuid='uuid-'+n,**kw)).encode()).decode()
  return self.relay.handle(dict(timestamp=stamp,nonce=nonce,payload=p,key=base64.b64encode(key.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)).decode(),signature=base64.b64encode(key.sign(f'{stamp}\n{nonce}\n{p}'.encode())).decode()))
 def invite(self):return self.req('a','contact_request',targetUuid='uuid-b')
 def accept(self):return self.req('b','contact_accept',target=self.ids['a'])
 def test_mutual_persistence_and_privacy(self):
  self.assertEqual([u['account'] for u in self.req('a')['users']],[self.ids['a']])
  with self.assertRaises(ValueError):self.req('a','message',target=self.ids['b'],body='hello')
  self.invite();self.assertEqual(len(self.req('b')['contactRequests']),1)
  self.assertEqual(self.req('c')['contactRequests'],[])
  self.assertEqual(len(self.req('a')['users']),1)
  with self.assertRaises(ValueError):self.req('c','contact_accept',target=self.ids['a'])
  self.assertEqual(len(self.accept()['users']),2)
  self.req('a','message',target=self.ids['b'],body='hello')
  self.req('b','message',target=self.ids['a'],body='hi')
  self.relay=Relay(self.path)
  self.assertEqual(len(self.req('a')['users']),2)
  self.assertEqual(len(self.req('b')['messages']),2)
  self.assertEqual(self.req('c')['messages'],[])
  self.assertEqual(len(self.req('a',room='other.example')['users']),1)
  self.assertEqual(self.req('b')['contactRequests'],[])
 def test_decline_cooldown_and_expiry(self):
  self.invite();self.req('b','contact_decline',target=self.ids['a'])
  self.assertEqual(self.req('b')['contactRequests'],[])
  self.assertEqual(len(self.req('a')['users']),1)
  with self.assertRaises(ValueError):self.invite()
  with self.relay.db() as db:db.execute('UPDATE contact_requests SET at=?',(int(time.time())-61,))
  self.invite()
  with self.relay.db() as db:db.execute('UPDATE contact_requests SET at=?',(int(time.time())-604801,))
  self.assertEqual(self.req('b')['contactRequests'],[])
  with self.assertRaises(ValueError):self.accept()
 def test_offline_wrong_room_duplicate_uuid_and_groups(self):
  with self.assertRaises(ValueError):self.req('a','contact_request',room='other.example',targetUuid='uuid-b')
  with self.relay.db() as db:db.execute('UPDATE users SET seen=0 WHERE account=?',(self.ids['b'],))
  with self.assertRaises(ValueError):self.invite()
  self.req('b')
  with self.relay.db() as db:db.execute('UPDATE users SET uuid=? WHERE account=?',('uuid-b',self.ids['c']))
  with self.assertRaises(ValueError):self.invite()
  self.req('c')
  with self.assertRaises(ValueError):self.req('a','group',name='unsolicited',members=[self.ids['b']])
  self.invite();self.accept();g=self.req('a','group',name='friends',members=[self.ids['b']])['groups'][0]['id']
  self.req('b','message',target=g,body='group works')
  self.assertEqual(len(self.req('b')['messages']),1)
 def test_batched_attachments_and_four(self):
  target=self.ids['b']
  digest='a'*64
  parts=['[vw-photo:1]'+digest+f':{index}:20:'+('A'*1600) for index in range(20)]
  with self.assertRaises(ValueError):self.req('a','attachment',target=target,parts=parts)
  self.assertIn('error',self.req('a','four',action='invite',target=target)['four'])
  self.invite();self.accept()
  self.assertEqual(self.req('a')['attachmentProtocol'],1)
  with self.assertRaises(ValueError):self.req('a','attachment',target=target,parts=parts+['invalid'])
  self.assertEqual(self.req('b')['messages'],[])
  for _ in range(2):self.req('a','attachment',target=target,parts=parts)
  self.assertEqual([row['body'] for row in self.req('b')['messages']],parts)
  self.assertEqual(self.req('c')['messages'],[])
  match=self.req('a','four',action='invite',target=target)['four']['match']
  match_id=match['id']
  self.assertEqual(self.req('b')['four']['match']['seat'],2)
  self.assertEqual(self.req('b',room='other.example')['four'],{})
  self.assertIn('error',self.req('c','four',action='accept',id=match_id)['four'])
  self.req('b','four',action='accept',id=match_id)
  self.assertIn('error',self.req('b','four',action='drop',id=match_id,column=0)['four'])
  self.assertIn('error',self.req('a','four',action='drop',id=match_id,column=7)['four'])
  for n,column in [('a',0),('b',0),('a',1),('b',1),('a',2),('b',2),('a',3)]:
   self.assertNotIn('error',self.req(n,'four',action='drop',id=match_id,column=column)['four'])
  other=self.req('b')['four']['match']
  self.assertEqual((other['state'],other['winner'],other['board'][-7:-3]),('finished',1,[1]*4))
  self.assertIn('error',self.req('b','four',action='drop',id=match_id,column=3)['four'])
if __name__=='__main__':unittest.main()

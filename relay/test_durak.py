import unittest
from durak import Tables, Game
class DurakTests(unittest.TestCase):
 def request(self,t,actor,action,**kw):return t.handle('server',actor,actor,dict(op='durak',action=action,**kw))
 def test_online_bots_privacy_and_scope(self):
  t=Tables();a=self.request(t,'alice','create');gid=a['game']['room']
  self.assertEqual(len(t.handle('other','bob','Bob',{})['rooms']),0)
  self.assertIsNone(self.request(t,'outsider','play',value=1)['game'])
  b=self.request(t,'bob','join',table=gid);self.assertEqual(len(b['game']['players']),2)
  self.request(t,'bob','bot');self.assertEqual(len(t.games['server',gid].seats),2)
  self.request(t,'alice','bot');self.assertEqual(len(t.games['server',gid].seats),3)
  self.request(t,'bob','start');self.assertFalse(t.games['server',gid].started)
  a=self.request(t,'alice','start')['game'];b=self.request(t,'bob','list')['game']
  self.assertEqual(len(a['hand']),6);self.assertEqual(len(b['hand']),6)
  self.assertFalse(set(a['hand'])&set(b['hand']))
  self.assertTrue(all('hand' not in p for p in a['players']))
  self.assertIsNone(self.request(t,'eve','join',table=gid)['game'])
  self.request(t,'bob','leave');self.assertIsNone(self.request(t,'bob','list')['game'])
 def test_bots_finish_and_conserve_cards(self):
  for _ in range(20):
   g=Game('human','Human');g.bot();g.bot();g.start('human')
   for s in g.seats:s['bot']=True
   for n in range(20000):
    g.at=0;g.step()
    cards=g.deck+g.attacks+[c for c in g.covers if c>=0]+[c for s in g.seats for c in s['hand']]
    self.assertEqual(len(cards),len(set(cards)))
    self.assertEqual(len(cards)+g.discarded,36)
    if g.over:break
   self.assertTrue(g.over,'Bots must finish a game')
if __name__=='__main__':unittest.main()

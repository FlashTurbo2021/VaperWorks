import base64
import hashlib
import json
import secrets
import tempfile
import time
import unittest
import uuid
from pathlib import Path

from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat

from phone_directory import CALL_PREFIX, PhoneError, admin_update, admin_view
from server import Relay

ROOM = 'phone.example'


class NumberTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.path = Path(temporary.name) / 'relay.sqlite3'
        self.relay = Relay(self.path)
        self.keys = {nick: Ed25519PrivateKey.generate() for nick in ('Alice', 'Bob', 'Carol', 'Dave')}
        self.ids = {nick: hashlib.sha256(self.public(key)).hexdigest() for nick, key in self.keys.items()}
        for nick in self.keys:
            self.sync(nick)

    @staticmethod
    def public(key):
        return key.public_key().public_bytes(Encoding.DER, PublicFormat.SubjectPublicKeyInfo)

    def sync(self, nick, op='sync', room=ROOM, **fields):
        key = self.keys[nick]
        stamp = int(time.time())
        nonce = secrets.token_hex(12)
        data = dict(room=room, op=op, nick=nick, uuid=nick, **fields)
        payload = base64.b64encode(json.dumps(data).encode()).decode()
        return self.relay.handle(dict(key=base64.b64encode(self.public(key)).decode(),
                                      timestamp=stamp, nonce=nonce, payload=payload,
                                      signature=base64.b64encode(key.sign(f'{stamp}\n{nonce}\n{payload}'.encode())).decode()))

    def admin(self, **fields):
        with self.relay.db() as db:
            return admin_update(db, ROOM, fields)

    def org(self, number='01 · МЧС', leader='Bob', org_id=''):
        return self.admin(action='organization', id=org_id, number=number, name='Служба', leader=self.ids[leader])

    def member(self, actor, org, action='add', **fields):
        return self.sync(actor, 'phone_members', org=org, action=action, phoneReady=True, **fields)['phoneDirectory']

    def dial(self, actor, number, room=ROOM, call_id=None):
        return self.sync(actor, 'phone_dial', room, number=number, id=call_id or str(uuid.uuid4()),
                         password='a'*20, phoneReady=False)['phoneDirectory']

    def test_assignment_persistence_uniqueness_and_room_isolation(self):
        self.admin(action='player', account=self.ids['Bob'], number='  000 A-42 / α  ')
        org_id = self.org()
        for duplicate in ('000 A-42 / α', '01 · МЧС'):
            with self.assertRaises(PhoneError):
                self.admin(action='player', account=self.ids['Alice'], number=duplicate)
        self.relay = Relay(self.path)
        response = self.sync('Bob', phoneReady=True)
        self.assertEqual(response['phoneDirectory']['number'], '000 A-42 / α')
        self.assertEqual(response['phoneDirectory']['organizations'][0]['id'], org_id)
        self.assertRegex(self.sync('Bob', room='other.example', phoneReady=True)['phoneDirectory']['number'], r'^[1-9][0-9]{7}$')
        self.assertEqual(self.sync('Bob')['phoneDirectory'], {})
        self.assertIn('error', self.dial('Alice', '000 A-42 / α', room='other.example'))
        self.admin(action='player', account=self.ids['Bob'], number='')
        self.assertRegex(self.sync('Bob', phoneReady=True)['phoneDirectory']['number'], r'^[1-9][0-9]{7}$')

    def test_automatic_numbers_and_one_sided_saves(self):
        numbers = {nick: self.sync(nick, phoneReady=True)['phoneDirectory']['number'] for nick in self.keys}
        self.assertEqual(len(set(numbers.values())), len(numbers))
        for number in numbers.values():
            self.assertRegex(number, r'^[1-9][0-9]{7}$')
        self.relay = Relay(self.path)
        self.assertEqual(self.sync('Alice', phoneReady=True)['phoneDirectory']['number'], numbers['Alice'])
        saved = self.sync('Alice', 'phone_save_contact', number=numbers['Bob'], phoneReady=True)['phoneDirectory']
        self.assertEqual(saved['contactNumbers'], {self.ids['Bob']: numbers['Bob']})
        self.assertEqual(saved['savedContacts'], [dict(account=self.ids['Bob'], nick='Bob', online=True)])
        self.assertEqual(self.sync('Bob', phoneReady=True)['phoneDirectory']['contactNumbers'], {})
        self.assertNotIn(self.ids['Bob'], {row['account'] for row in self.sync('Alice')['users']})
        self.assertIn('error', self.sync('Alice', 'phone_save_contact', number=numbers['Alice'], phoneReady=True)['phoneDirectory'])
        self.assertEqual(self.dial('Carol', numbers['Bob'])['peer'], self.ids['Bob'])

    def test_confirmed_exchange_shares_numbers_in_both_directions(self):
        alice = self.sync('Alice', phoneReady=True)['phoneDirectory']['number']
        bob = self.sync('Bob', phoneReady=True)['phoneDirectory']['number']
        self.sync('Alice', 'phone_save_contact', number=bob, phoneReady=True)
        self.sync('Alice', 'contact_request', targetUuid='Bob')
        self.assertEqual(self.sync('Bob', phoneReady=True)['phoneDirectory']['contactNumbers'], {})
        self.sync('Bob', 'contact_accept', target=self.ids['Alice'])
        self.assertEqual(self.sync('Alice', phoneReady=True)['phoneDirectory']['contactNumbers'], {self.ids['Bob']: bob})
        self.assertEqual(self.sync('Bob', phoneReady=True)['phoneDirectory']['contactNumbers'], {self.ids['Alice']: alice})
        self.admin(action='player', account=self.ids['Alice'], number='A / 001')
        self.assertEqual(self.sync('Bob', phoneReady=True)['phoneDirectory']['contactNumbers'], {self.ids['Alice']: 'A / 001'})

    def test_roster_is_scoped_to_the_current_leader(self):
        org_id = self.org()
        self.assertIn('error', self.member('Alice', org_id, memberNick='Carol'))
        self.assertIn('notice', self.member('Bob', org_id, memberNick='carol'))
        self.assertEqual(self.sync('Alice', phoneReady=True)['phoneDirectory']['organizations'], [])
        self.assertNotIn('members', self.sync('Carol', phoneReady=True)['phoneDirectory']['organizations'][0])
        self.org(leader='Carol', org_id=org_id)
        self.assertIn('error', self.member('Bob', org_id, memberNick='Dave'))
        self.assertIn('notice', self.member('Carol', org_id, memberNick='Dave'))
        self.assertIn('notice', self.member('Carol', org_id, action='remove', member=self.ids['Dave']))
        with self.relay.db() as db:
            organization = admin_view(db, ROOM)['organizations'][0]
            self.assertEqual((organization['leader'], organization['members']), (self.ids['Carol'], []))

    def test_personal_number_calls_without_opening_max_messages(self):
        number = '314 ext. Ж'
        self.admin(action='player', account=self.ids['Bob'], number=number)
        self.sync('Bob', phoneReady=True)
        result = self.dial('Alice', number)
        self.assertEqual(result['peer'], self.ids['Bob'])
        call_id = result['id']
        self.assertEqual(self.dial('Alice', number, call_id=call_id)['peer'], self.ids['Bob'])
        message, = self.sync('Bob', phoneReady=True)['messages']
        self.assertEqual(message['sender'], self.ids['Alice'])
        self.assertTrue(json.loads(message['body'][len(CALL_PREFIX):])['numbered'])
        self.assertEqual(self.sync('Carol', phoneReady=True)['messages'], [])
        untrusted = self.sync('Carol', 'phone_signal', action='end', id=call_id)
        self.assertIn('error', untrusted['phoneDirectory'])
        self.assertNotIn('error', self.sync('Bob', 'phone_signal', action='accept', id=call_id)['phoneDirectory'])
        self.assertEqual(json.loads(self.sync('Alice')['messages'][-1]['body'][len(CALL_PREFIX):])['action'], 'accept')
        self.assertNotIn('error', self.sync('Alice', 'phone_signal', action='end', id=call_id)['phoneDirectory'])
        with self.assertRaisesRegex(ValueError, 'обменяйтесь контактами'):
            self.sync('Alice', 'message', target=self.ids['Bob'], body='hello')

    def test_organization_routes_to_leader_then_available_members(self):
        number = '01 · МЧС'
        org_id = self.org(number)
        self.member('Bob', org_id, memberNick='Carol')
        self.sync('Bob', phoneReady=True)
        self.sync('Carol', phoneReady=True)
        first_call = self.dial('Alice', number)
        self.assertEqual(first_call['peer'], self.ids['Bob'])
        self.assertEqual(self.dial('Dave', number)['peer'], self.ids['Carol'])
        self.assertIn('error', self.dial('Carol', number))
        self.sync('Alice', 'phone_signal', action='end', id=first_call['id'])
        self.sync('Bob', phoneReady=False)
        self.assertIn('error', self.dial('Alice', number))

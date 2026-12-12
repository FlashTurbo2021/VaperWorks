import json
import time
import unittest
import uuid

import test_phone_directory as fixtures

ROOM = fixtures.ROOM


class CallSceneTests(unittest.TestCase):
    def setUp(self):
        fixture = fixtures.NumberTests()
        fixture.setUp()
        self.addCleanup(fixture.doCleanups)
        self.sync = fixture.sync
        self.ids = fixture.ids
        for nick in ('Bob', 'Carol'):
            self.sync(nick, 'contact_request', targetUuid='Alice')
            self.sync('Alice', 'contact_accept', target=self.ids[nick])
        self.call_id = str(uuid.uuid4())

    def signal(self, actor, peer, want, frame=None, call_id=None, room=ROOM):
        scene = dict(id=call_id or self.call_id, peer=self.ids[peer], want=want)
        if frame is not None:
            scene['frame'] = frame
        return self.sync(actor, room=room, callScene=scene)['callScene']

    def test_handset_appearance_reaches_a_bystander_in_the_same_room(self):
        device = 'vaporworks:handset/014/ba2547/30363b/10'
        dimension = 'minecraft:overworld'
        self.sync('Alice', 'puff', device=device, phase='bind', dimension=dimension)
        event, = self.sync('Dave')['events']
        body = json.loads(event['body'])
        self.assertEqual((body['uuid'], body['dimension'], body['device']), ('Alice', dimension, device))
        self.assertEqual(self.sync('Dave', room='other.example')['events'], [])
        self.sync('Alice', 'puff', device='vaporworks:handset/off', phase='bind', dimension=dimension)
        lowered, = self.sync('Dave', eventCursor=event['id'])['events']
        self.assertEqual(json.loads(lowered['body'])['device'], 'vaporworks:handset/off')

    def test_only_requested_and_reciprocal_in_same_room(self):
        self.assertNotIn('frame', self.signal('Alice', 'Bob', False, 'dGVzdA=='))
        self.assertFalse(self.signal('Bob', 'Alice', True)['wanted'])
        self.assertTrue(self.signal('Alice', 'Bob', False, 'dGVzdA==')['wanted'])
        self.assertEqual(self.signal('Bob', 'Alice', True)['frame'], 'dGVzdA==')
        self.assertNotIn('frame', self.signal('Carol', 'Alice', True))
        self.assertNotIn('frame', self.signal('Bob', 'Alice', True, call_id=str(uuid.uuid4())))
        self.assertEqual(self.signal('Bob', 'Alice', True, room='other.example'), {})
        self.assertNotIn('frame', self.signal('Bob', 'Alice', False))
        self.sync('Alice')
        self.assertNotIn('frame', self.signal('Bob', 'Alice', True))

    def test_invalid_or_expired_frame_is_ignored(self):
        self.signal('Bob', 'Alice', True)
        for invalid in ('!*', 'a' * 22001):
            self.signal('Alice', 'Bob', False, invalid)
            self.assertNotIn('frame', self.signal('Bob', 'Alice', True))
        self.signal('Alice', 'Bob', False, 'dGVzdA==')
        from unittest.mock import patch
        with patch('server.time.monotonic', return_value=time.monotonic()+5):
            self.assertNotIn('frame', self.signal('Bob', 'Alice', True))

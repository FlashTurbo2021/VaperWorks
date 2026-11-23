#!/usr/bin/env python3
import argparse,getpass
from admin import set_credentials
p=argparse.ArgumentParser(description='Create or rotate the single web operator account; existing sessions are invalidated.')
p.add_argument('--config',default='/var/lib/vaporworks-relay/admin.json');p.add_argument('--user',default='admin');p.add_argument('--origin',default='https://max-2d0aa513.nip.io');a=p.parse_args()
password=getpass.getpass('New password (16+ characters): ')
if password!=getpass.getpass('Repeat password: '):raise SystemExit('Passwords differ')
set_credentials(a.config,a.user,password,a.origin)
print('Operator configured. Keep the config readable only by root and the relay service.')

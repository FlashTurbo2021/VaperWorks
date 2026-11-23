#!/usr/bin/env python3
"""Isolated real-Chrome bridge regression check. Run gradle build first; uses a temporary profile and local HTTP fixtures."""
import socket,struct,subprocess,tempfile,threading,time,queue,http.server,pathlib,os
root=pathlib.Path(__file__).resolve().parents[1]
class Handler(http.server.BaseHTTPRequestHandler):
 def do_GET(self):
  body=('<title>Fixture</title><h1>'+self.path+'</h1>').encode();self.send_response(200);self.end_headers();self.wfile.write(body)
 def log_message(self,*a):pass
http=http.server.ThreadingHTTPServer(('127.0.0.1',0),Handler);threading.Thread(target=http.serve_forever,daemon=True).start()
server=socket.socket();server.bind(('127.0.0.1',0));server.listen();server.settimeout(30)
folder=tempfile.TemporaryDirectory(prefix='vapor-browser-check-');log=open('/tmp/vapor-browser32-runtime.log','w')
cp=str(root/'build/browser/resources/browser/runtime.jar')+':'+':'.join(str(p) for p in (root/'build/resources/client/browser/lib').glob('*.jar'))
proc=subprocess.Popen([str(pathlib.Path(os.environ.get('JAVA_HOME','/usr/lib/jvm/java-25-openjdk'))/'bin/java'),f'-Dphone.port={server.getsockname()[1]}','-Dphone.token=test32','-cp',cp,'org.cef.browser.PhoneBrowserRuntime'],cwd=folder.name,stdout=log,stderr=log)
try:
 conn,_=server.accept();conn.settimeout(30)
 def exact(n):
  b=b''
  while len(b)<n:
   x=conn.recv(n-len(b))
   if not x:raise EOFError()
   b+=x
  return b
 def utfread():return exact(struct.unpack('>H',exact(2))[0]).decode()
 assert utfread()=='test32'
 events=queue.Queue();addresses=[]
 def reader():
  try:
   while True:
    op=exact(1)[0]
    if op==1:
     w,h=struct.unpack('>ii',exact(8));exact(w*h*4)
    elif op in [2,3]:
     v=utfread();events.put((op,v))
     if op==3:addresses.append(v)
    elif op==5:exact(1)
    elif op==6:events.put((6,''))
    elif op!=4:raise ValueError(op)
  except Exception as e:events.put((-1,str(e)))
 threading.Thread(target=reader,daemon=True).start()
 def utf(s):b=s.encode();return struct.pack('>H',len(b))+b
 def send(op,*parts):conn.sendall(bytes([op])+b''.join(utf(x) for x in parts))
 def wait(op,value=None):
  end=time.time()+25
  while time.time()<end:
   item=events.get(timeout=max(.01,end-time.time()))
   if item[0]==-1:raise RuntimeError(item)
   if item[0]==op and (value is None or item[1]==value):return
  raise TimeoutError((op,value))
 base=f'http://127.0.0.1:{http.server_port}'
 send(9,'','browser');send(12);send(1,base+'/a');wait(3,base+'/a');time.sleep(.25)
 send(1,base+'/b');wait(3,base+'/b');time.sleep(.25)
 send(2);wait(3,base+'/a');time.sleep(.25)
 send(2);wait(6)
 # Switching applications resets boundary; back cannot escape to browser A/B.
 send(9,'127.0.0.1','youtube');send(1,base+'/youtube');wait(3,base+'/youtube');time.sleep(.25)
 mark=len(addresses)
 for _ in range(8):send(2)
 time.sleep(.6)
 assert addresses[mark:]==[],addresses[mark:]
 send(9,'','browser');send(12);send(1,base+'/fresh');wait(3,base+'/fresh');time.sleep(.25);send(2);wait(6)
 assert 'about:blank' not in addresses,addresses
 print('BROWSER_PROTOCOL_OK: back, native home boundary, 8 repeated back clicks, app isolation, reset/new search; no about:blank')
finally:
 proc.terminate()
 try:proc.wait(timeout=8)
 except subprocess.TimeoutExpired:proc.kill();proc.wait()
 http.shutdown();server.close();log.close();folder.cleanup()

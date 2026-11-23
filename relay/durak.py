"""Authoritative, server-scoped Durak tables. Never expose another player's hand."""
import random, secrets, threading, time

def rank(c): return 14 if c%13==0 else c%13+1
def beats(d,a,t): return rank(d)>rank(a) if d//13==a//13 else d//13==t//13 and a//13!=t//13

class Game:
    def __init__(self, owner, name):
        self.id=secrets.token_hex(12); self.owner=owner; self.name=name+' · онлайн'
        self.seats=[]; self.deck=[]; self.attacks=[]; self.covers=[]
        self.started=self.over=self.taking=False
        self.trump=self.attacker=self.defender=self.limit=self.discarded=self.revision=0
        self.status='Ожидаем игроков'; self.at=time.monotonic(); self.seen=self.at
        self.join(owner,name)
    def changed(self): self.revision+=1; self.at=time.monotonic()
    def seat(self,actor): return next((i for i,s in enumerate(self.seats) if s['id']==actor),-1)
    def join(self,actor,name,bot=False):
        if self.started or len(self.seats)>=6 or self.seat(actor)>=0:return False
        self.seats.append(dict(id=actor,name=name,bot=bot,hand=[]));self.changed();return True
    def bot(self): return self.join('bot:'+secrets.token_hex(8),'Бот '+str(sum(s['bot'] for s in self.seats)+1),True)
    def active(self,i): return not self.started or bool(self.deck or self.seats[i]['hand'])
    def next(self,i): return next(((i+n)%len(self.seats) for n in range(1,len(self.seats)+1) if self.active((i+n)%len(self.seats))),i)
    def round(self): self.limit=min(6,len(self.seats[self.defender]['hand']));self.taking=False;self.status=self.seats[self.attacker]['name']+' атакует'
    def start(self,actor):
        if actor!=self.owner or self.started or len(self.seats)<2:return False
        self.deck=[s*13+(0 if r==14 else r-1) for s in range(4) for r in range(6,15)]
        random.SystemRandom().shuffle(self.deck);self.trump=self.deck[0]
        for _ in range(6):
            for s in self.seats:s['hand'].append(self.deck.pop())
        choices=[(rank(c),i) for i,s in enumerate(self.seats) for c in s['hand'] if c//13==self.trump//13]
        self.attacker=min(choices)[1] if choices else 0;self.started=True;self.defender=self.next(self.attacker);self.round();self.changed();return True
    def play(self,actor,card,target):
        who=self.seat(actor)
        if who<0 or not self.started or self.over or card not in self.seats[who]['hand']:return False
        if who==self.defender:
            nxt=self.next(who)
            transfer=not self.taking and self.attacks and len(self.attacks)<6 and all(c<0 for c in self.covers) and all(rank(c)==rank(card) for c in self.attacks) and len(self.seats[nxt]['hand'])>=len(self.attacks)+1
            if transfer:
                self.attacks.append(card);self.covers.append(-1);self.attacker=who;self.defender=nxt;self.limit=min(6,len(self.seats[nxt]['hand']));self.status=self.seats[nxt]['name']+' отбивается'
            else:
                if target<0 or target>=len(self.attacks) or self.covers[target]>=0:
                    target=next((i for i,c in enumerate(self.attacks) if self.covers[i]<0 and beats(card,c,self.trump)),-1)
                if self.taking or target<0 or self.covers[target]>=0 or not beats(card,self.attacks[target],self.trump):return False
                self.covers[target]=card
        else:
            if not self.active(who) or len(self.attacks)>=self.limit or (not self.attacks and who!=self.attacker):return False
            if self.attacks and not any(c>=0 and c%13==card%13 for c in self.attacks+self.covers):return False
            self.attacks.append(card);self.covers.append(-1)
        self.seats[who]['hand'].remove(card);self.changed();self.status='Подкидывайте или завершите ход' if self.taking else self.seats[self.defender]['name']+' отбивается' if -1 in self.covers else 'Все карты отбиты';return True
    def take(self,actor):
        if not self.started or self.over or self.seat(actor)!=self.defender or not self.attacks or self.taking or -1 not in self.covers:return False
        self.taking=True;self.status='Защитник берёт · можно подкинуть';self.changed();return True
    def end(self,actor):
        if not self.started or self.over or self.seat(actor)!=self.attacker or not self.attacks or (not self.taking and -1 in self.covers):return False
        old=self.defender;took=self.taking
        if took:self.seats[old]['hand']+=self.attacks+[c for c in self.covers if c>=0]
        else:self.discarded+=len(self.attacks)*2
        self.attacks=[];self.covers=[]
        order=[(self.attacker+n)%len(self.seats) for n in range(len(self.seats)) if (self.attacker+n)%len(self.seats)!=old]+[old]
        for i in order:
            while len(self.seats[i]['hand'])<6 and self.deck:self.seats[i]['hand'].append(self.deck.pop())
        remaining=[s for s in self.seats if s['hand']]
        if not self.deck and len(remaining)<=1:self.over=True;self.status=remaining[0]['name']+' — дурак' if remaining else 'Ничья'
        else:self.attacker=self.next(old) if took or not self.active(old) else old;self.defender=self.next(self.attacker);self.round()
        self.changed();return True
    def step(self):
        if not self.started or self.over or time.monotonic()-self.at<(2.8 if self.attacks and (self.taking or -1 not in self.covers) else 1.4):return
        cost=lambda c:rank(c)+(20 if c//13==self.trump//13 else 0)
        s=self.seats[self.defender]
        if s['bot'] and not self.taking and -1 in self.covers:
            target=self.covers.index(-1);cards=sorted((c for c in s['hand'] if beats(c,self.attacks[target],self.trump)),key=cost)
            if cards:self.play(s['id'],cards[0],target)
            else:self.take(s['id'])
            return
        s=self.seats[self.attacker]
        if s['bot']:
            for c in sorted(s['hand'],key=cost):
                if self.play(s['id'],c,0):return
            self.end(s['id'])
    def view(self,actor):
        me=self.seat(actor)
        return dict(room=self.id,owner=self.owner,started=self.started,over=self.over,status=self.status,players=[dict(id=s['id'],name=s['name'],cards=len(s['hand']),bot=s['bot'],out=self.started and not self.deck and not s['hand']) for s in self.seats],hand=sorted(self.seats[me]['hand'],key=lambda c:(c//13,rank(c))) if me>=0 else [],attacks=list(self.attacks),covers=list(self.covers),trump=self.trump,deck=len(self.deck),discarded=self.discarded,attacker=self.attacker,defender=self.defender,limit=self.limit,taking=self.taking,revision=self.revision)

class Tables:
    def __init__(self):self.games={};self.lock=threading.RLock()
    def handle(self,room,actor,name,p):
        with self.lock:
            now=time.monotonic()
            self.games={k:g for k,g in self.games.items() if now-g.seen<1800}
            game=next((g for (r,_),g in self.games.items() if r==room and g.seat(actor)>=0),None)
            op=p.get('action','list') if p.get('op')=='durak' else 'list';error=''
            if op=='create' and game is None:
                if sum(r==room for r,_ in self.games)>=64:error='Слишком много столов'
                else:
                    game=Game(actor,name);self.games[room,game.id]=game
                    for _ in range(max(0,min(5,int(p.get('value',0))))):game.bot()
            elif op=='join' and game is None:
                candidate=self.games.get((room,str(p.get('table',''))))
                if candidate and candidate.join(actor,name):game=candidate
                else:error='Стол уже недоступен'
            elif op=='leave' and game:
                if game.started:game.seats[game.seat(actor)]['bot']=True
                else:
                    game.seats.pop(game.seat(actor));game.changed()
                if game.owner==actor and game.seats:game.owner=next((s['id'] for s in game.seats if not s['bot']),game.seats[0]['id'])
                # A departed seat belongs to a bot, never resumes implicitly.
                for s in game.seats:
                    if s['id']==actor:s['id']='bot:'+secrets.token_hex(8)
                if not any(not s['bot'] for s in game.seats):self.games.pop((room,game.id),None)
                game=None
            elif game and op not in ('list','create','join'):
                value=int(p.get('value',0));ok=False
                if op=='bot' and actor==game.owner:ok=game.bot()
                elif op=='start':ok=game.start(actor)
                elif op=='play':ok=game.play(actor,value%64,value//64)
                elif op=='take':ok=game.take(actor)
                elif op=='end':ok=game.end(actor)
                if not ok:error='Этот ход сейчас недоступен'
            if game:game.seen=now;game.step()
            rooms=[dict(id=g.id,name=g.name,players=len(g.seats)) for (r,_),g in self.games.items() if r==room and not g.started]
            return dict(rooms=rooms,game=game.view(actor) if game else None,error=error)

'use strict';
const $=id=>document.getElementById(id);let csrf='',tab='players',offset=0,before='',busy=false,refreshQueued=false,playerSearch='',smokeTarget='';
const names={players:'Игроки',phone:'Номера и организации',messages:'Переписки MAX',smoke:'Студия дыма',rules:'Наборы восстановления',audit:'Журнал действий'};
function notice(text,error=false){$('status').textContent=text;$('status').classList.toggle('error',error)}
function signedIn(user){$('login').hidden=true;$('workspace').hidden=false;$('logout').hidden=false;$('identity').textContent=user}
function signedOut(){$('login').hidden=false;$('workspace').hidden=true;$('logout').hidden=true;$('password').value='';resetPlayerTable();$('identity').textContent='Защищённый вход';$('title').textContent='Добро пожаловать';csrf=''}
async function api(op,data,query={}){const options={credentials:'same-origin',cache:'no-store',headers:{}};if(data!==undefined){options.method='POST';options.headers={'Content-Type':'application/json','X-CSRF-Token':csrf};options.body=JSON.stringify(data)}const r=await fetch('/admin/api/'+op+'?'+new URLSearchParams(query),options);const result=await r.json();if(!r.ok){if(r.status===401&&op!=='login')signedOut();throw new Error(result.error||'Ошибка запроса')}return result}
function node(tag,text,className){const n=document.createElement(tag);if(text!==undefined)n.textContent=text;if(className)n.className=className;return n}
function date(sec){return new Date(sec*1000).toLocaleString('ru-RU')}
function room(){return $('room').value.trim()}
function selectTab(name){tab=name;for(const key of Object.keys(names))$(key).hidden=key!==name;for(const b of document.querySelectorAll('[data-tab]')){if(b.dataset.tab===name)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current')}$('title').textContent=names[name]}
function globalPlayers(){return $('players-scope').value === 'global'}
async function loadPlayers(){
    const global = globalPlayers();
    const selectedRoom = room();
    const query = global ? {scope:'global', q:playerSearch, offset} : {room:selectedRoom, offset};
    const result = await api('players', undefined, query);
    if(!csrf || tab !== 'players' || global !== globalPlayers() || query.offset !== offset ||
        (global ? query.q !== playerSearch : selectedRoom !== room())) return;

    $('contact-players').replaceChildren(...(global ? [] : result.rows.map(player => {
        const option = node('option', player.nick);
        option.value = player.account;
        return option;
    })));
    const body = $('players-body');
    body.replaceChildren();
    for(const player of result.rows){
        const row = node('tr');
        const online = player.current && result.now - player.seen < 15;
        row.append(node('td', player.nick));
        if(global) row.append(node('td', player.room));
        row.append(
            node('td', online ? 'В сети' : player.current ? 'Не в сети' : 'Ранее', online ? 'online' : 'offline'),
            node('td', player.mod_version ?? 'Неизвестна'),
            node('td', date(player.seen)),
            node('td', player.account)
        );
        const actions = node('td');
        for(const [label, section] of [['Чат','messages'], ['Дым','smoke']]){
            if(section === 'smoke' && !online) continue;
            const button = node('button', label);
            button.type = 'button';
            button.onclick = () => {
                if(room() !== player.room){
                    if(![...$('room').options].some(option => option.value === player.room)){
                        const option = node('option', player.room);
                        option.value = player.room;
                        $('room').append(option);
                    }
                    $('room').value = player.room;
                    $('contacts-form').reset();
                }
                if(section === 'messages') $('account').value = player.account;
                else smokeTarget = player.account;
                selectTab(section);
                before = '';
                refresh();
            };
            actions.append(button);
        }
        if(!global){
            const contact = node('button', 'В обмен');
            contact.type = 'button';
            contact.onclick = () => {
                const sender = $('contact-sender'), target = $('contact-target');
                if(!sender.value || sender.value === player.account){
                    sender.value = player.account;
                    target.focus();
                }else{
                    target.value = player.account;
                    $('contacts-form').querySelector('button').focus();
                }
            };
            actions.append(contact);
        }
        row.append(actions, node('td', player.ip ?? '—', 'player-ip'));
        body.append(row);
    }
    if(!result.rows.length){
        const row = node('tr');
        const message = node('td', global ? 'Игроки не найдены' : 'Пока нет игроков на этом сервере');
        message.colSpan = global ? 8 : 7;
        row.append(message);
        body.append(row);
    }
    $('players-prev').disabled = offset === 0;
    $('players-next').disabled = !result.hasMore;
}
async function loadSmokePlayers(){
    const selectedRoom = room();
    const result = await api('players', undefined, {room:selectedRoom});
    if(tab !== 'smoke' || room() !== selectedRoom) return;
    const selected = smokeTarget || $('target').value;
    smokeTarget = '';
    $('target').replaceChildren(...result.rows.filter(player => result.now - player.seen < 15).map(player => {
        const option = node('option', player.nick);
        option.value = player.account;
        return option;
    }));
    if([...$('target').options].some(option => option.value === selected)) $('target').value = selected;
}
let phonePlayers = [], phoneOrganizations = [];
function phoneOption(value, label){
    const option = node('option', label);
    option.value = value;
    return option;
}
function phonePlayerNumber(){
    const account = $('phone-player').value;
    $('phone-player-number').value = phonePlayers.find(player => player.account === account)?.number ?? '';
}
function phoneOrganization(){
    const org = phoneOrganizations.find(org => org.id === $('phone-org').value);
    $('phone-org-name').value = org?.name ?? '';
    $('phone-org-number').value = org?.number ?? '';
    $('phone-leader').value = org?.leader ?? '';
    $('phone-roster').textContent = org?.members.length ? 'Участники: ' + org.members.map(member => member.nick).join(', ') : '';
}
async function loadPhone(){
    const selectedRoom = room();
    const result = await api('phone', undefined, {room:selectedRoom});
    if(!csrf || tab !== 'phone' || room() !== selectedRoom) return;
    phonePlayers = result.players;
    phoneOrganizations = result.organizations;
    const selectedOrg = $('phone-org').value;
    for(const id of ['phone-player', 'phone-leader']){
        const select = $(id);
        const previous = select.value;
        select.replaceChildren(phoneOption('', 'Выберите игрока'),
            ...phonePlayers.map(player => phoneOption(player.account, player.nick + ' · ' + player.account.slice(0, 8))));
        if(phonePlayers.some(player => player.account === previous)) select.value = previous;
    }
    $('phone-org').replaceChildren(phoneOption('', 'Новая организация'),
        ...phoneOrganizations.map(org => phoneOption(org.id, org.name + ' · ' + org.number + ' · ' + org.leaderNick)));
    if(phoneOrganizations.some(org => org.id === selectedOrg)) $('phone-org').value = selectedOrg;
    phonePlayerNumber();
    phoneOrganization();
}
$('phone-player').onchange = phonePlayerNumber;
$('phone-org').onchange = phoneOrganization;
for(const [formId, action] of [['phone-player-form', 'player'], ['phone-org-form', 'organization']]){
    $(formId).onsubmit = async event => {
        event.preventDefault();
        const selectedRoom = room();
        const submit = event.submitter;
        const fields = Object.fromEntries(new FormData(event.currentTarget));
        submit.disabled = true;
        try{
            const result = await api('phone', {...fields, room:selectedRoom, action});
            if(tab === 'phone' && selectedRoom === room()){
                await loadPhone();
                if(action === 'organization' && result.id){
                    $('phone-org').value = result.id;
                    phoneOrganization();
                }
                notice('Сохранено');
            }
        }catch(error){notice(error.message, true)}
        finally{submit.disabled = false}
    };
}
async function loadRooms(){const r=await api('rooms'),selected=room();$('room').replaceChildren(...r.rooms.map(v=>{const o=node('option',v);o.value=v;return o}));if(r.rooms.includes(selected))$('room').value=selected;else if(r.rooms.includes('play.neft.games'))$('room').value='play.neft.games';$('room').disabled=!r.rooms.length}
function messageBody(m){const match=/^\[vw-photo:1\]([a-f0-9]{64}):(\d+):(\d+):/.exec(m.body);if(!match)return node('pre',m.body);if(Number(match[2])!==0)return null;const a=node('a');a.href='/admin/api/photo?'+new URLSearchParams({room:room(),sender:m.sender,target:m.target,id:match[1]});a.target='_blank';a.rel='noopener';const img=node('img');img.src=a.href;img.alt='Фото от '+m.nick;img.loading='lazy';img.className='message-photo';img.onerror=()=>{a.replaceChildren(node('span','Фото недоступно или ещё загружается'))};a.append(img);return a}
async function refresh(){if(!csrf)return;if(busy){refreshQueued=true;return}busy=true;try{notice('');await loadRooms();if(tab==='players')await loadPlayers();if(tab==='phone')await loadPhone();if(tab==='smoke')await loadSmokePlayers();if(tab==='messages'){const r=await api('messages',undefined,{room:room(),q:$('search').value,account:$('account').value,...(before?{before}:{})});const list=$('message-list');if(!before)list.replaceChildren();for(const m of r.rows){const content=messageBody(m);if(!content)continue;const card=node('article',undefined,'message');card.append(node('header',m.nick+' → '+m.recipient+' · '+date(m.at)),content,node('small','Сообщение #'+m.id));list.append(card)}before=r.rows.length?String(r.rows.at(-1).id):before;$('older').disabled=r.rows.length<100;if(!list.children.length)list.append(node('p','Сообщений нет'));const g=await api('groups',undefined,{room:room()});$('groups-list').replaceChildren(...g.rows.map(v=>node('div',v.name+' · '+v.members+' участников · '+v.id)))}if(tab==='rules'){const r=await api('rules',undefined,{room:room()});$('rule-json').value=JSON.stringify(r.rules,null,2)}if(tab==='audit'){const r=await api('audit');$('audit-list').replaceChildren(...r.rows.map(v=>node('div',date(v.at)+' · '+v.operator+' · '+v.action+' · '+v.room+' · '+v.detail)))}$('updated').textContent='Обновлено '+new Date().toLocaleTimeString('ru-RU')}catch(e){notice(e.message,true)}finally{busy=false;if(refreshQueued){refreshQueued=false;refresh()}}}
$('login-form').onsubmit=async e=>{e.preventDefault();const b=e.submitter;b.disabled=true;try{const r=await api('login',{user:$('user').value,password:$('password').value});csrf=r.csrf;$('password').value='';signedIn(r.user);selectTab('players');await refresh()}catch(err){notice(err.message,true)}finally{b.disabled=false}};
$('logout').onclick=async()=>{try{await api('logout',{});signedOut();notice('Вы вышли')}catch(e){notice(e.message,true)}};
for(const b of document.querySelectorAll('[data-tab]'))b.onclick=()=>{selectTab(b.dataset.tab);before='';refresh()};
$('room').onchange=()=>{if(!globalPlayers())offset=0;before='';smokeTarget='';$('contacts-form').reset();$('phone-player-form').reset();$('phone-org-form').reset();refresh()};
function resetPlayerTable(){
    offset=0;
    $('players-body').replaceChildren();
    $('players-prev').disabled=true;
    $('players-next').disabled=true;
}
$('players-scope').onchange=()=>{
    const global=globalPlayers();
    for(const id of ['player-search-label','player-search-submit','player-server-column']) $(id).hidden=!global;
    $('contacts-form').hidden=global;
    resetPlayerTable();
    refresh();
};
$('players-filter').onsubmit=e=>{
    e.preventDefault();
    playerSearch=$('player-search').value.trim();
    resetPlayerTable();
    refresh();
};$('refresh').onclick=()=>{before='';refresh()};$('players-prev').onclick=()=>{offset=Math.max(0,offset-100);refresh()};$('players-next').onclick=()=>{offset+=100;refresh()};$('search-form').onsubmit=e=>{e.preventDefault();before='';refresh()};$('older').onclick=refresh;
$('rules-form').onsubmit=async e=>{e.preventDefault();try{await api('rules',{room:room(),rules:JSON.parse($('rule-json').value)});notice('Правила сохранены. Клиенты получат их при следующем обновлении.')}catch(err){notice(err.message,true)}};
$('smoke-form').onsubmit=async e=>{e.preventDefault();try{await api('smoke',{room:room(),account:$('target').value,shape:$('shape').value,color:$('color').value,duration:Number($('duration').value),scale:Number($('scale').value),...($('shape').value==='drawing'?{points:drawingPoints()}:{})});notice('Команда отправлена. Эффект увидят обновлённые клиенты поблизости.')}catch(err){notice(err.message,true)}};
let strokes=[],activeStroke=null;
function drawingPoints(){const raw=[];for(const stroke of strokes){for(let i=0;i<stroke.length;i++){const b=stroke[i],a=stroke[Math.max(0,i-1)],n=Math.max(1,Math.ceil(Math.hypot(b[0]-a[0],b[1]-a[1])/.025));for(let j=1;j<=n;j++)raw.push([a[0]+(b[0]-a[0])*j/n,a[1]+(b[1]-a[1])*j/n])}}if(raw.length<=128)return raw;return Array.from({length:128},(_,i)=>raw[Math.round(i*(raw.length-1)/127)])}
const canvas=$('preview');
canvas.style.touchAction='none';
function drawAt(e){const r=canvas.getBoundingClientRect(),x=Math.max(-1,Math.min(1,((e.clientX-r.left)/r.width-.5)*2)),y=Math.max(-1,Math.min(1,(.5-(e.clientY-r.top)/r.height)*2));if(!activeStroke)return;
const last=activeStroke.at(-1);if(!last||Math.hypot(last[0]-x,last[1]-y)>.018){if(strokes.flat().length<2048)activeStroke.push([x,y]);preview()}}
canvas.onpointerdown=e=>{if($('shape').value!=='drawing'||e.button!==0)return;activeStroke=[];strokes.push(activeStroke);canvas.setPointerCapture(e.pointerId);drawAt(e)};
canvas.onpointermove=e=>{if(activeStroke)drawAt(e)};
function finishStroke(){activeStroke=null}
canvas.onpointerup=finishStroke;canvas.onpointercancel=finishStroke;canvas.onlostpointercapture=finishStroke;
$('drawing-clear').onclick=()=>{strokes=[];finishStroke();preview()};$('drawing-undo').onclick=()=>{strokes.pop();finishStroke();preview()};
function preview(){const c=$('preview'),g=c.getContext('2d'),shape=$('shape').value,s=Number($('scale').value);g.clearRect(0,0,c.width,c.height);g.fillStyle=$('color').value;g.shadowColor=$('color').value;g.shadowBlur=12;if(shape==='drawing'){for(const [x,y] of drawingPoints()){g.beginPath();g.arc(230+x*230,180-y*180,3,0,7);g.fill()}}else for(let i=0;i<100;i++){const a=i/100*Math.PI*2;let x,y;if(shape==='heart'){x=Math.pow(Math.sin(a),3);y=-(13*Math.cos(a)-5*Math.cos(2*a)-2*Math.cos(3*a)-Math.cos(4*a))/16}else if(shape==='spiral'){x=Math.cos(a*3)*(.25+.65*i/100);y=1-2*i/100}else if(shape==='ring'){x=Math.cos(a);y=Math.sin(a)}else{x=Math.cos(a)*Math.sin(i*12.3);y=Math.sin(a)*Math.sin(i*8.7)}g.beginPath();g.arc(230+x*95*s,175+y*95*s,shape==='cloud'?8:3,0,7);g.fill()}$('drawing-count').textContent=shape==='drawing'?drawingPoints().length+' / 128 точек · размер в игре задаётся справа':'';$('drawing-undo').disabled=shape!=='drawing'||!strokes.length;$('drawing-clear').disabled=shape!=='drawing'||!strokes.length;canvas.style.cursor=shape==='drawing'?'crosshair':'default';$('duration-value').value=$('duration').value;$('scale-value').value=$('scale').value}
for(const id of ['shape','color','duration','scale'])$(id).oninput=preview;preview();
(async()=>{try{const r=await api('session');csrf=r.csrf;signedIn(r.user);selectTab('players');await refresh()}catch{signedOut()}})();
setInterval(()=>{if(!document.hidden&&csrf&&(tab==='players'||tab==='smoke'))refresh()},7000);

$('contacts-form').onsubmit=async e=>{
    e.preventDefault();
    const form=e.currentTarget, buttons=[...form.querySelectorAll('button')];
    const mode=e.submitter?.value||'request';
    const sender=$('contact-sender').value.trim(),target=$('contact-target').value.trim();
    if(sender===target){notice('Выберите двух разных игроков',true);return}
    buttons.forEach(b=>b.disabled=true);
    try{
        await api('contacts',{room:room(),mode,sender,target});
        notice(mode==='add'?'Контакты добавлены обоим игрокам':'Запрос обмена отправлен');
    }catch(error){notice(error.message,true)}
    finally{buttons.forEach(b=>b.disabled=false)}
};

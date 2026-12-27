// Offline checks. All Google services and the mail transport are simulated.
'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const crypto = require('node:crypto');
const source = fs.readFileSync(process.argv[2] || path.join(__dirname,'Code.gs'),'utf8');
const id = 'deadbeef-dead-4000-8000-000000000001';
const sample = 'آزمون فینکت\nSubject: Example\nCoffee ☕ ۱۲۳';
const request = process.argv[3] ? fs.readFileSync(process.argv[3],'utf8') : 'FINCKET/1 '+id+'\n'+sample;
const tpl = source.replace("const FINCKET_SENDER = '';", "const FINCKET_SENDER = 'test.sender@gmail.com';")
                  .replace("const FINCKET_RECIPIENT = '';", "const FINCKET_RECIPIENT = 'test.recipient@gmail.com';");
const sender = tpl.match(/const FINCKET_SENDER = '([^']+)';/)[1];
const recipient = tpl.match(/const FINCKET_RECIPIENT = '([^']+)';/)[1];
if (process.env.TEST_SENDER) assert.equal(sender,process.env.TEST_SENDER);
if (process.env.TEST_RECEIVER) assert.equal(recipient,process.env.TEST_RECEIVER);
function make(code=tpl) {
  const state = {now:1000000000000, mails:[], settings:new Map(), user:sender, quota:100, locked:false};
  const store = {getProperty:k=>state.settings.get(k)||null,
    setProperty(k,v){if (state.failSave && v.endsWith(',1]]')) throw Error('simulated');
                     state.settings.set(k,v);return store;}};
  const ctx = {
    Date:{now:()=>state.now}, console:{log(){}},
    MailApp:{getRemainingDailyQuota:()=>state.quota,sendEmail(to,sub,body){
      if (state.fail) throw Error('simulated');
      state.mails.push({to,sub,body});}},
    ContentService:{createTextOutput:content=>({setMimeType:type=>({type,content})}),MimeType:{TEXT:'text/plain'}},
    Session:{getEffectiveUser:()=>({getEmail:()=>state.user})},
    PropertiesService:{getScriptProperties:()=>store},
    LockService:{getScriptLock:()=>({tryLock:()=>!state.blocked && (state.locked=true),hasLock:()=>state.locked,
      releaseLock(){state.locked=false;}})},
    Utilities:{DigestAlgorithm:{SHA_256:'sha256'},Charset:{UTF_8:'utf8'},
      computeDigest:(algorithm,text,enc)=>crypto.createHash(algorithm).update(text,enc).digest(),
      base64EncodeWebSafe:b=>b.toString('base64url')}
  };
  vm.runInNewContext(code,ctx,{timeout:1500});
  state.ctx=ctx;
  state.enable=()=>ctx.setupFincket();
  state.ping=()=>ctx.doGet().content;
  state.send=(contents=request,type='text/plain; charset=UTF-8')=>{
    const data={contents,type,length:Buffer.byteLength(contents)};
    const answer=ctx.doPost({postData:data,parameter:{to:'other@example.org',subject:'edited'}});
    assert.equal(answer.type,'text/plain');assert.equal(state.locked,false);
    return answer.content;
  };
  return state;
}
let tests=0;
function test(label,fn){fn();console.log('pass',label);tests++;}
const reply=s=>'FINCKET/1 '+s+' '+id;
test('setup, anonymous readiness, no mail on GET',()=>{
 const t=make();assert.equal(t.ping(),'FINCKET OFF');assert.equal(t.send(),reply('OFF'));
 t.enable();assert.equal(t.ping(),'FINCKET READY');assert.equal(t.mails.length,0);
});
test('different Google account rejected',()=>{
 const t=make();t.enable();t.user='different@example.org';
 assert.throws(t.enable);assert.equal(t.ping(),'FINCKET OFF');assert.equal(t.send(),reply('OFF'));assert.equal(t.mails.length,0);
});
test('Gmail primary name with dots removed',()=>{
 const t=make();t.user=sender.split('@')[0].replaceAll('.','')+'@gmail.com';
 t.enable();assert.equal(t.ping(),'FINCKET READY');
});
test('actual client UTF-8 body with fixed routing and subject',()=>{
 const t=make();t.enable();assert.equal(t.send(),reply('ACCEPTED'));
 assert.deepEqual(t.mails,[{to:recipient,sub:'Fincket Report',body:sample}]);
 assert.ok(!JSON.stringify([...t.settings]).includes('Coffee'));
});
test('ignore header-looking content and external query values',()=>{
 const t=make();t.enable();const body='Bcc: someone@example.com\nTo: someone@example.org\nSubject: other';
 t.send('FINCKET/1 '+id+'\n'+body);
 assert.deepEqual(t.mails,[{to:recipient,sub:'Fincket Report',body}]);
});
test('invalid body, request ID, media and size',()=>{
 const t=make();t.enable();
 for(const s of ['', 'FINCKET/1 '+id+'\n  ',request.replace(id,'123'),request+'\0',
       'FINCKET/1 '+id+'\n'+'x'.repeat(2001),'x'.repeat(8193)])assert.equal(t.send(s),'FINCKET/1 INVALID');
 assert.equal(t.send(request,'application/json'),'FINCKET/1 INVALID');
 assert.equal(t.ctx.doPost().content,'FINCKET/1 INVALID');assert.equal(t.mails.length,0);
});
test('2000 Persian characters, same ID repeated',()=>{
 const t=make();t.enable();const body='FINCKET/1 '+id+'\n'+'ب'.repeat(2000);
 assert.equal(t.send(body),reply('ACCEPTED'));assert.equal(t.send(body),reply('ACCEPTED'));assert.equal(t.mails.length,1);
});
test('concurrent request is limited',()=>{
 const t=make();t.enable();t.blocked=true;assert.equal(t.send(),reply('LIMITED'));assert.equal(t.mails.length,0);
});
test('minute cap and moving window',()=>{
 const t=make();t.enable();for(let i=0;i<5;i++)assert.equal(t.send(request+i),reply('ACCEPTED'));
 assert.equal(t.send(),reply('LIMITED'));t.now+=60000;assert.equal(t.send(),reply('ACCEPTED'));
});
test('daily limit, bounded store, expiry',()=>{
 const t=make();t.enable();for(let i=0;i<60;i++){assert.equal(t.send(request+i),reply('ACCEPTED'));t.now+=60000;}
 assert.ok(t.settings.get('fincket_mail_window_v1').length<9000);
 assert.equal(t.send(),reply('LIMITED'));t.now+=86400000;assert.equal(t.send(),reply('ACCEPTED'));
});
test('provider quota exhausted',()=>{
 const t=make();t.enable();t.quota=0;assert.equal(t.send(),reply('LIMITED'));assert.equal(t.mails.length,0);
});
test('mail exception never returns success',()=>{
 const t=make();t.enable();t.fail=true;assert.equal(t.send(),reply('UNCERTAIN'));t.fail=false;
 assert.equal(t.send(),reply('UNCERTAIN'));assert.equal(t.mails.length,0);
});
test('ambiguous delivery on last write does not resend',()=>{
 const t=make();t.enable();t.failSave=true;assert.equal(t.send(),reply('UNCERTAIN'));t.failSave=false;
 assert.equal(t.send(),reply('UNCERTAIN'));assert.equal(t.mails.length,1);
});
console.log(tests+' Apps Script simulations passed. No real email sent.');

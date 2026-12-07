'use strict';
// One bounded export cache. Original JPEGs and credentials never enter this store separately.
window.LokiPhotoExport=(()=>{
 let memory=null,controller=null,revision=0,dbPromise;
 const db=()=>dbPromise||(dbPromise=new Promise((resolve,reject)=>{const request=indexedDB.open('loki-photo-export-v1',1);request.onupgradeneeded=()=>request.result.createObjectStore('cache');request.onsuccess=()=>resolve(request.result);request.onerror=()=>reject(request.error);}));
 async function read(){if(memory)return memory;try{const d=await db();memory=await new Promise((resolve,reject)=>{const t=d.transaction('cache'),q=t.objectStore('cache').get('active');q.onsuccess=()=>resolve(q.result||null);q.onerror=()=>reject(q.error);});}catch{}if(memory&&Date.now()-memory.createdAt>86400000){await discard();return null;}return memory;}
 async function store(value){memory=value;try{const d=await db();await new Promise((resolve,reject)=>{const t=d.transaction('cache','readwrite');t.objectStore('cache').put(value,'active');t.oncomplete=resolve;t.onerror=()=>reject(t.error);});}catch{/* Private browsers retain resumable data in this tab only. */}}
 async function discard(){revision++;if(controller)controller.abort();memory=null;try{const d=await db();await new Promise((resolve,reject)=>{const t=d.transaction('cache','readwrite');t.objectStore('cache').delete('active');t.oncomplete=resolve;t.onerror=()=>reject(t.error);});}catch{}}
 async function download(ids,plan,token,progress,currentToken){
  if(controller)throw Error('保存処理中です');if(plan.photos!==ids.length||!plan.snapshot||plan.entries!==ids.length+3)throw Error('保存対象を確認できません。画面を更新してください');
  const key=JSON.stringify(ids);let state=await read();if(state&&state.key===key&&state.snapshot!==plan.snapshot)throw Error('保存元が変わりました。「一時データを破棄」して取得し直してください');
  if(!state||state.key!==key){await discard();state={key,snapshot:plan.snapshot,parts:[],received:0,createdAt:Date.now(),complete:false};await store(state);}
  const ticket=revision;controller=new AbortController();let pending=[],pendingBytes=0;
  const flush=async()=>{if(!pendingBytes||ticket!==revision)return;state.parts.push(new Blob(pending));state.received+=pendingBytes;pending=[];pendingBytes=0;await store(state);};
  try{
   if(!state.complete){
    const offset=state.received;progress(offset,plan.estimatedBytes,offset>0);
    const response=await fetch('/web/api/photos-archive',{method:'POST',headers:{'Content-Type':'application/json','X-Loki-Web-Token':token},body:JSON.stringify({ids,snapshot:plan.snapshot,offset}),cache:'no-store',signal:controller.signal});
    if(!response.ok){let j;try{j=await response.json();}catch{}throw Error(j?.error||'接続を確認してください');}
    if(response.headers.get('X-Loki-Export-Snapshot')!==plan.snapshot||Number(response.headers.get('X-Loki-Resume-Offset'))!==offset)throw Error('保存元または再開位置が変わりました');
    const reader=response.body.getReader();while(true){const part=await reader.read();if(part.done)break;if(ticket!==revision||currentToken()!==token){await reader.cancel();throw Error('接続が切り替わりました');}pending.push(part.value);pendingBytes+=part.value.byteLength;if(state.received+pendingBytes>512*1024*1024){await reader.cancel();throw Error('保存データが上限を超えました');}progress(state.received+pendingBytes,plan.estimatedBytes,offset>0);if(pendingBytes>=4*1024*1024)await flush();}
    await flush();state.complete=true;await store(state);
   }
   const blob=new Blob(state.parts,{type:'application/zip'});if(blob.size<22)throw Error('ZIPが途中で切れています');const tail=new DataView(await blob.slice(-22).arrayBuffer());if(tail.getUint32(0,true)!==0x06054b50||tail.getUint16(10,true)!==plan.entries){state.complete=false;await store(state);throw Error('選択した全枚数のZIPを確認できません。一時データを破棄して再取得してください');}if(ticket!==revision||currentToken()!==token)throw Error('接続が切り替わりました');return blob;
  }catch(error){await flush();if(error.name==='AbortError')throw Error('保存を中止しました。同じ選択で続きから再開できます');throw error;}finally{controller=null;}
 }
 document.addEventListener('loki-session-cleared',()=>{discard();});
 return {download,async pending(){const s=await read();return s?JSON.parse(s.key):[];},cancel(){controller?.abort();},discard};
})();

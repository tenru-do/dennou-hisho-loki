'use strict';
(()=>{
 const panel=document.getElementById('deviceStatusPanel'),refresh=document.getElementById('deviceStatusRefresh'),copy=document.getElementById('deviceDiagnosticCopy'),text=document.getElementById('deviceStatusText');
 if(!panel||!refresh||!copy||!text)return;
 let diagnostic='',epoch=0;
 async function load(){const id=++epoch;diagnostic='';copy.disabled=true;refresh.disabled=true;try{const state=await api('device-status');if(id!==epoch)return;text.textContent=state.summary||'状態は未確認です。';diagnostic=typeof state.diagnostic==='string'?state.diagnostic:'';copy.disabled=!diagnostic;}catch{if(id===epoch)text.textContent='状態を取得できません。スマホとの接続を確認してください。';}finally{if(id===epoch)refresh.disabled=false;}}
 refresh.addEventListener('click',load);
 panel.addEventListener('toggle',()=>{if(panel.open)load();});
 copy.addEventListener('click',async()=>{if(!diagnostic)return;try{await navigator.clipboard.writeText(diagnostic);note('写真・会話本文を含まない診断をコピーしました。');}catch{const dialog=document.createElement('dialog'),area=document.createElement('textarea'),close=document.createElement('button');area.value=diagnostic;area.readOnly=true;area.rows=16;close.textContent='閉じる';close.onclick=()=>{dialog.close();dialog.remove();};dialog.append(area,close);document.body.append(dialog);dialog.showModal();area.select();}});
 const clear=()=>{epoch++;diagnostic='';copy.disabled=true;refresh.disabled=false;text.textContent='接続が解除されました。';};document.getElementById('logout')?.addEventListener('click',clear);document.addEventListener('loki-session-cleared',clear);
})();

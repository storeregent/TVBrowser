// Invoked only by browser-owned fullscreen remote actions, not by page startup.
(function (action, slot) {
  'use strict';
  function media(e) { return e && /^(VIDEO|AUDIO)$/.test(e.tagName); }
  function state(v, r) {
    r.pausedAfter=v.paused; r.tAfter=v.currentTime; r.readyState=v.readyState;
    return r;
  }
  function emit(v, r) {
    var text=JSON.stringify(state(v,r));
    if (!r.pending) delete v[slot];
    return text;
  }
  if (action==='poll' || action==='cancel') {
    var marked=Array.from(document.querySelectorAll('video,audio')).find(function(v){return !!v[slot];});
    if (!marked) return JSON.stringify({found:null,error:'target_detached'});
    var record=marked[slot];
    if (action==='cancel') {delete marked[slot];return JSON.stringify({found:true,error:'cancelled'});}
    return emit(marked,record);
  }
  var fs=document.fullscreenElement || document.webkitFullscreenElement;
  var v=media(fs)?fs:(fs&&fs.querySelector?fs.querySelector('video'):null);
  if (!v) {
    v=Array.from(document.querySelectorAll('video')).filter(function(e){return !e.paused&&!e.ended;})
      .sort(function(a,b){var x=a.getBoundingClientRect(),y=b.getBoundingClientRect();return y.width*y.height-x.width*x.height;})[0];
  }
  if (!v) return JSON.stringify({found:false,pausedBefore:null,pausedAfter:null,tBefore:null,tAfter:null,readyState:null});
  var r={found:true,pausedBefore:v.paused,pausedAfter:v.paused,tBefore:v.currentTime,tAfter:v.currentTime,
    readyState:v.readyState,pending:false,error:null};
  v[slot]=r;
  try {
    if (action==='toggle') action=v.paused?'play':'pause';
    if (action==='play') {
      r.pending=true;
      Promise.resolve(v.play()).then(function(){r.pending=false;},function(e){r.error=e.name||String(e);r.pending=false;});
    } else if (action==='pause') v.pause();
    else if (action==='rewind' || action==='forward') {
      if (v.readyState<1 || Number.isNaN(v.duration)) throw new Error('metadata_unavailable');
      v.currentTime=Math.max(0,Math.min(v.duration,v.currentTime+(action==='forward'?10:-10)));
    } else throw new Error('unknown_action');
  } catch (e) {r.error=e.name+': '+e.message;r.pending=false;}
  return emit(v,r);
})

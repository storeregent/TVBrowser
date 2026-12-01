// Passive media diagnostics: no autoplay, network requests, worker or bridge.
(function () {
  'use strict';
  var v = document.getElementById('v');
  var source = document.currentScript.dataset.source;
  function log(event, extra) {
    var data = {event: event, code: v.error ? v.error.code : 0, currentTime: v.currentTime, source: source};
    if (extra) Object.keys(extra).forEach(function (key) { data[key] = extra[key]; });
    console.log('M27_VIDEO ' + JSON.stringify(data));
  }
  log('canPlayType', {
    avc1_mp4a: v.canPlayType('video/mp4; codecs="avc1.42E01E,mp4a.40.2"'),
    ac3: v.canPlayType('audio/mp4; codecs="ac-3"'),
    ec3: v.canPlayType('audio/mp4; codecs="ec-3"')
  });
  v.addEventListener('playing', function () { log('playing'); });
  v.addEventListener('error', function () { log('error', {message: v.error ? v.error.message : ''}); });
  var seen = {}, last = 0;
  v.addEventListener('timeupdate', function () {
    if (v.currentTime < last) seen = {};
    last = v.currentTime;
    [1, 5].forEach(function (n) {
      if (v.currentTime >= n && !seen[n]) { seen[n] = true; log('timeupdate', {milestone: n}); }
    });
  });
}());

// M2.9 evidence only: observe state/focus, never change focus/playback/time.
(function () {
  var v = document.getElementById('v');
  function state(event) {
    var fs = document.fullscreenElement || document.webkitFullscreenElement;
    var seekable=[];for(var i=0;i<v.seekable.length;i++)seekable.push({start:v.seekable.start(i),end:v.seekable.end(i)});
    console.log('M29_STATE ' + JSON.stringify({event:typeof event==='string'?event:(event&&event.type)||'sample',
      networkState:v.networkState,seekable:seekable,paused:v.paused, currentTime:v.currentTime,
      duration:Number.isFinite(v.duration)?v.duration:null, readyState:v.readyState,
      fullscreen:!!fs, activeElement:document.activeElement?document.activeElement.id:null}));
  }
  ['loadstart','loadedmetadata','stalled','suspend','error','playing','pause','seeking','seeked'].forEach(function(e){v.addEventListener(e,state);});
  document.addEventListener('fullscreenchange',state);
  document.addEventListener('webkitfullscreenchange',state);
  document.addEventListener('focusin',state);
  setInterval(function(){if(document.fullscreenElement||document.webkitFullscreenElement)state();},250);
}());

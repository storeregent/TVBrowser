// No autonomous fetches, fetch handler, remote imports or real filter data.
self.addEventListener('install',e=>e.waitUntil(self.skipWaiting()));
self.addEventListener('activate',e=>e.waitUntil(self.clients.claim()));
self.addEventListener('message',e=>e.waitUntil((async()=>{
 const statuses=await Promise.all(e.data.urls.map(async url=>{
  // Defense in depth: only the two shipped fake names, never arbitrary network URLs.
  if(!['ads.w0-test.invalid','metrics.w0-test.invalid'].includes(new URL(url).hostname))return -2;
  try{return (await fetch(url,{mode:'cors',credentials:'omit',cache:'no-store'})).status;}catch(_){return -1;}
 }));
 e.ports[0].postMessage({run:e.data.run,statuses});
})()));

#!/usr/bin/env python3
"""Blocking remote evidence: one release route and one measured media result per press."""
import importlib.util
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

spec = importlib.util.spec_from_file_location('m29', Path(__file__).with_name('check-m29.py'))
m29 = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m29)

def rows_from(path, offset=0):
    result=[]
    with open(path,'rb') as f:
        f.seek(offset)
        text=f.read().decode('utf-8',errors='replace')
    for line in text.splitlines():
        try: result.append(json.loads(line[line.index('{'):]))
        except ValueError: pass
    return result

def rows(path):
    return rows_from(path,0)

def native_page(path):
    root=ET.parse(path).getroot()
    texts=[n.get('text','') for n in root.iter('node')]
    assert 'Back' in texts and 'Reload' in texts, 'HUD must remain visible during page-focus setup'
    outside_focused=False
    inside_focused=False
    def walk(node, in_webview=False):
        nonlocal outside_focused, inside_focused
        in_webview=in_webview or node.get('class')=='android.webkit.WebView'
        if node.get('focused')=='true':
            if in_webview: inside_focused=True
            else: outside_focused=True
        for child in node:
            walk(child,in_webview)
    walk(root)
    return (not outside_focused) and inside_focused

def focused_nodes(path):
    root=ET.parse(path).getroot()
    items=[]
    def walk(node, in_webview=False):
        in_webview=in_webview or node.get('class')=='android.webkit.WebView'
        if node.get('focused')=='true':
            scope='web' if in_webview else 'non-web'
            cls=node.get('class','<unknown>')
            label=next(((c.get('text') or c.get('content-desc') or '').strip()
                        for c in node.iter('node')
                        if (c.get('text') or c.get('content-desc') or '').strip()),'')
            rid=(node.get('resource-id') or '').strip()
            items.append(f"{scope}:{cls}(text={label!r},id={rid!r})" if rid else f"{scope}:{cls}(text={label!r})")
        for child in node:
            walk(child,in_webview)
    walk(root)
    return ', '.join(items) if items else 'none'

def key_seen(path, offset, code):
    actions={r.get('data',{}).get('action') for r in rows_from(path,offset)
             if r.get('event')=='KEY_EVENT' and r.get('data',{}).get('keyCode')==code}
    return {'DOWN','UP'}<=actions

def focus_event_seen(path, offset):
    for r in rows_from(path,offset):
        ev=r.get('event')
        if ev in ('MAIN_FRAME_ERROR_PANEL_FOCUS','FULLSCREEN_RETURN_FOCUS','FULLSCREEN_FOCUS'):
            return True
        if ev=='CONSOLE' and r.get('data',{}).get('message','').startswith('M28_PAGE_FOCUS '):
            return True
    return False

def step_changed(nav_path, offset, prev_xml, curr_xml):
    if focus_event_seen(nav_path,offset):
        return True
    prev=Path(prev_xml)
    return (not prev.exists()) or prev.read_bytes()!=Path(curr_xml).read_bytes()

def focus_diag(path):
    data=rows(path) if Path(path).exists() else []
    wv=[r['data'] for r in data if r.get('event')=='WEBVIEW_FOCUS'][-6:]
    keys=[{k:r['data'].get(k) for k in ('keyCode','action','focus','focusIsWebView')}
          for r in data if r.get('event')=='KEY_EVENT'][-6:]
    return json.dumps(dict(webviewFocus=wv,recentKeys=keys))

def page_ready(path, offset):
    slice_rows=rows_from(path,offset)
    wv=[r['data'] for r in slice_rows if r.get('event')=='WEBVIEW_FOCUS']
    if not wv or not any(w.get('state')=='gained' and w.get('hasFocus') is True for w in wv):
        return False
    if any(w.get('state')=='lost' or w.get('hasFocus') is False for w in wv):
        return False
    win=[]
    for r in slice_rows:
        if r.get('event')=='CONSOLE':
            msg=r.get('data',{}).get('message','')
            if msg.startswith('M28_WINDOW_FOCUS '):
                try: win.append(json.loads(msg.split(' ',1)[1]))
                except ValueError: pass
    return bool(win) and win[-1].get('hasFocus') is True

def can_repress(path, offset, code):
    all_rows=rows(path) if Path(path).exists() else []
    all_wv=[r['data'] for r in all_rows if r.get('event')=='WEBVIEW_FOCUS']
    if not all_wv or all_wv[-1].get('state')!='gained' or all_wv[-1].get('hasFocus') is not True:
        return False
    slice_rows=rows_from(path,offset)
    if any(r.get('event')=='WEBVIEW_FOCUS' and (r.get('data',{}).get('state')=='lost' or r.get('data',{}).get('hasFocus') is False)
           for r in slice_rows):
        return False
    keys=[r['data'] for r in slice_rows if r.get('event')=='KEY_EVENT' and r.get('data',{}).get('keyCode')==code]
    if len(keys)!=2 or [k.get('action') for k in keys]!=['DOWN','UP']:
        return False
    if not all(k.get('focusIsWebView') is True for k in keys):
        return False
    if any(r.get('event')=='CONSOLE' and r.get('data',{}).get('message','').startswith('M28_PAGE_FOCUS ')
           for r in slice_rows):
        return False
    return True

def setup_represses(path):
    rep=Path(path).with_name('represses.jsonl')
    if not rep.exists():
        return []
    out=[]
    for line in rep.read_text(errors='replace').splitlines():
        line=line.strip()
        if line:
            try: out.append(json.loads(line))
            except ValueError: pass
    return out

def hud_down(data):
    pf_idx=next((i for i,r in enumerate(data)
                 if r.get('event')=='PAGE_FINISHED' and 'm27/video-local.html' in (r.get('data',{}).get('url') or '')),None)
    assert pf_idx is not None,'missing video-local PAGE_FINISHED'
    down_idx=next((i for i in range(pf_idx+1,len(data))
                   if data[i].get('event')=='KEY_EVENT' and data[i].get('data',{}).get('action')=='DOWN'),None)
    assert down_idx is not None,'missing HUD Down KEY_EVENT after PAGE_FINISHED'
    down_ev=data[down_idx]['data']
    assert down_ev.get('keyCode')==20 and down_ev.get('focusIsWebView') is False,('first post-load key must be HUD Down',down_ev)
    pre_wv=[r['data'] for r in data[:down_idx] if r.get('event')=='WEBVIEW_FOCUS']
    assert not pre_wv,('WebView focus ping-pong/event before HUD Down',pre_wv)
    down_up_idx=next((i for i in range(down_idx+1,len(data))
                      if data[i].get('event')=='KEY_EVENT' and data[i].get('data',{}).get('keyCode')==20 and data[i].get('data',{}).get('action')=='UP'),None)
    assert down_up_idx is not None,'missing HUD Down UP KEY_EVENT'
    first_down_idx=next((i for i in range(down_up_idx+1,len(data))
                         if data[i].get('event')=='KEY_EVENT' and data[i].get('data',{}).get('action')=='DOWN'),None)
    assert first_down_idx is not None,'missing first page key DOWN after HUD Down'
    first_code=data[first_down_idx]['data'].get('keyCode')
    first_up_idx=next((i for i in range(first_down_idx+1,len(data))
                       if data[i].get('event')=='KEY_EVENT' and data[i].get('data',{}).get('keyCode')==first_code and data[i].get('data',{}).get('action')=='UP'),None)
    assert first_up_idx is not None,'missing first page key UP after HUD Down'
    between_wv=[r['data'] for r in data[down_idx:first_down_idx] if r.get('event')=='WEBVIEW_FOCUS']
    assert any(w.get('state')=='gained' and w.get('hasFocus') is True for w in between_wv),('missing WEBVIEW_FOCUS gained after HUD Down',between_wv)
    during_wv=[r['data'] for r in data[down_idx:first_up_idx+1] if r.get('event')=='WEBVIEW_FOCUS']
    assert not any(w.get('state')=='lost' or w.get('hasFocus') is False for w in during_wv),('WEBVIEW_FOCUS lost before/during first page key',during_wv)
    pk_down,pk_up=data[first_down_idx]['data'],data[first_up_idx]['data']
    assert pk_down.get('focusIsWebView') is True and pk_down.get('focus')=='android.webkit.WebView',('first page key DOWN not focused on WebView',pk_down)
    assert pk_up.get('focusIsWebView') is True and pk_up.get('focus')=='android.webkit.WebView',('first page key UP not focused on WebView',pk_up)
    return dict(preWebViewFocus=pre_wv,hudDown={k:down_ev.get(k) for k in ('keyCode','action','focus','focusIsWebView')},
                transitionWebViewFocus=between_wv,
                firstPageKey=[{k:e.get(k) for k in ('keyCode','action','focus','focusIsWebView')} for e in (pk_down,pk_up)])

def press(data, code, stage):
    route=[r['data'] for r in data if r.get('event')=='FULLSCREEN_ROUTE']
    media=[r['data'] for r in data if r.get('event')=='FULLSCREEN_MEDIA']
    assert len(route)==1 and len(media)==1, ('not one route/media per press',route,media)
    assert route[0]['keyCode']==code and route[0]['stage']==stage and route[0]['drop'] is None,route
    assert media[0]['keyCode']==code and media[0]['found'] is True and media[0]['fallback'] is False and not media[0].get('error'),media
    assert route[0]['action']==media[0]['action'],(route,media)
    keys=[r['data'] for r in data if r.get('event')=='KEY_EVENT' and r['data'].get('keyCode')==code]
    assert len(keys)==2 and [k.get('action') for k in keys]==['DOWN','UP'], ('missing/duplicate key trace',keys)
    assert all(k.get('stage')==stage for k in keys), keys
    return dict(route=route[0],media=media[0],keys=keys)

if __name__=='__main__':
    mode,path=sys.argv[1:3]
    if mode=='native-page':
        sys.exit(0 if native_page(path) else 1)
    if mode=='focused-nodes':
        print(focused_nodes(path))
        sys.exit(0)
    if mode=='key-seen':
        sys.exit(0 if key_seen(path,int(sys.argv[3]),int(sys.argv[4])) else 1)
    if mode=='step-changed':
        sys.exit(0 if step_changed(path,int(sys.argv[3]),sys.argv[4],sys.argv[5]) else 1)
    if mode=='focus-diag':
        print(focus_diag(path))
        sys.exit(0)
    if mode=='page-ready':
        sys.exit(0 if page_ready(path,int(sys.argv[3])) else 1)
    if mode=='can-repress':
        sys.exit(0 if can_repress(path,int(sys.argv[3]),int(sys.argv[4])) else 1)
    data=rows(path)
    if mode=='count':
        Path(sys.argv[3]).write_text(str(len(data)))
    elif mode=='hud-down':
        hd=hud_down(data);hd['setupRepresses']=setup_represses(path)
        print('::notice::M210_HUD_DOWN '+json.dumps(hd))
    elif mode=='press':
        n=int(Path(sys.argv[3]).read_text());print('::notice::M210_PRESS '+json.dumps(press(data[n:],int(sys.argv[4]),sys.argv[5])))
    elif mode=='ready':
        sha,entry=sys.argv[3:5]
        hd=hud_down(data);hd['setupRepresses']=setup_represses(path)
        ready=[r['data'] for r in data if r.get('event')=='FULLSCREEN_READY']
        assert ready and ready[-1]['sha']==sha and ready[-1]['version']=='0.4.7-m2.10.3' and ready[-1]['flavor']=='standard' and ready[-1]['entry']==entry and ready[-1]['hudVisible'] is True,ready
        focus=[r['data'] for r in data if r.get('event')=='FULLSCREEN_FOCUS']
        assert any(f.get('depth',0)>0 and f.get('inCustom') and not f.get('wrapperFallback') and f.get('target')!='android.widget.FrameLayout' for f in focus),focus
        wv=[r['data'] for r in data if r.get('event')=='WEBVIEW_FOCUS'][-6:]
        keys=[{k:r['data'].get(k) for k in ('keyCode','action','focus','focusIsWebView')}
              for r in data if r.get('event')=='KEY_EVENT'][-8:]
        print('::notice::M210_READY '+json.dumps(dict(ready=ready,focus=focus,hudDown=hd,setupRepresses=setup_represses(path),webviewFocus=wv,recentKeys=keys)))
    elif mode=='back':
        assert any(r.get('event')=='BACK_DISPATCH' and r['data'].get('handledBy')=='fullscreen_exit' for r in data),'host Back callback bypassed'
        assert any(r.get('event')=='FULLSCREEN_HIDE' for r in data),'no fullscreen hide'
        assert any(r.get('event')=='FULLSCREEN_RETURN_FOCUS' and r['data'].get('target')=='WebView' and r['data'].get('hasFocus') for r in data),'no page exit focus'
        print('::notice::M210_BACK host fullscreen_exit + hide + WebView focus PASS')

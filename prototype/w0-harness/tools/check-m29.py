#!/usr/bin/env python3
"""Outcome assertions on passive video state, never native delivery as proof."""
import json
from pathlib import Path
import sys
import time

def states(path):
    result=[]
    for line in Path(path).read_text(errors='replace').splitlines():
        try:
            row=json.loads(line[line.index('{'):]);msg=row.get('data',{}).get('message','')
            if msg.startswith('M29_STATE '):result.append(json.loads(msg.split(' ',1)[1]))
        except (ValueError,KeyError):pass
    return result

def outcome(before, after, action):
    assert before['readyState']>=1 and after['readyState']>=1, 'metadata not ready'
    assert before['fullscreen'] and after['fullscreen'], 'not fullscreen'
    if action=='toggle': assert after['paused'] != before['paused'], 'paused did not toggle'
    elif action=='right': assert after['currentTime'] >= before['currentTime']+5, 'time did not advance >=5s'
    elif action=='left': assert after['currentTime'] <= before['currentTime']-5, 'time did not rewind >=5s'
    elif action=='pause': assert after['paused'], 'explicit pause did not pause'
    else: raise AssertionError('unknown action')

if __name__=='__main__':
    mode,path=sys.argv[1:3]
    if mode=='media':
        records=[]
        for line in Path(path).read_text(errors='replace').splitlines():
            try: row=json.loads(line[line.index('{'):])
            except ValueError: continue
            if row.get('event')=='FULLSCREEN_MEDIA': records.append(row['data'])
        for code,action,count in ((23,'toggle',2),(22,'forward',1),(21,'rewind',1)):
            matches=[d for d in records if d.get('keyCode')==code and d.get('action')==action]
            assert len(matches)>=count, (code,action,'missing browser result',records)
            for data in matches:
                assert data.get('found') is True and data.get('fallback') is False and not data.get('error'),data
                before=dict(paused=data['pausedBefore'],currentTime=data['tBefore'],readyState=data['readyState'],fullscreen=True)
                after=dict(paused=data['pausedAfter'],currentTime=data['tAfter'],readyState=data['readyState'],fullscreen=True)
                outcome(before,after,{'toggle':'toggle','forward':'right','rewind':'left'}[action])
        print('FULLSCREEN_MEDIA real JS results agree: 2 OK toggles and +/-seek outcomes');sys.exit(0)
    if mode=='before':
        data=states(path);assert data and data[-1]['fullscreen']
        Path(sys.argv[3]).write_text(json.dumps({'count':len(data),'state':data[-1]}));sys.exit(0)
    if mode=='ready':
        end=time.monotonic()+20
        while time.monotonic()<end:
            data=states(path)
            if data and data[-1]['readyState']>=1:print('metadata ready',data[-1]);sys.exit(0)
            time.sleep(.1)
        print('::error::M29 readyState never reached 1 within 20s');sys.exit(1)
    if mode=='outcome':
        prior=json.loads(Path(sys.argv[3]).read_text());action=sys.argv[4];end=time.monotonic()+5
        while time.monotonic()<end:
            data=states(path)
            if len(data)>prior['count']:
                try:outcome(prior['state'],data[-1],action)
                except AssertionError:pass
                else:
                    print(json.dumps({'action':action,'before':prior['state'],'after':data[-1]}));sys.exit(0)
            time.sleep(.1)
        print('::error::M29_OUTCOME_FAIL',action,'before=',prior['state'],'after=',data[-1] if data else None);sys.exit(1)

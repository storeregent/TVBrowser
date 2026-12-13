package dev.tvbrowse.browser.engine.webview

import android.webkit.WebView
import java.util.Locale

/** The sole main-source owner of fixed, reviewed page queries (L-18). Main thread only. */
internal class PageScript(private val view: WebView) {
    /** Observe only geometry; page text and URLs never cross this boundary. */
    fun focusedElementBounds(result: (FocusBoundsResult) -> Unit) {
        view.evaluateJavascript("($FOCUSED_ELEMENT_BOUNDS)()") { raw -> result(parseFocusBounds(raw)) }
    }

    fun canScrollUpAt(xCss: Float, yCss: Float, result: (ScrollUpResult?) -> Unit) {
        val script = scrollUpScript(xCss, yCss)
        if (script == null) {
            result(null)
            return
        }
        view.evaluateJavascript(script) { raw -> result(parseScrollUpResult(raw)) }
    }
}

internal enum class ScrollUpResult { Yes, No, Unknown }

/** No page text or caller-provided strings enter the script. */
internal fun scrollUpScript(x: Float, y: Float): String? {
    if (!validCoordinate(x) || !validCoordinate(y)) return null
    val coords = String.format(Locale.ROOT, "%.3f,%.3f", x, y)
    return "($SCROLL_UP_AT)($coords)"
}

private fun validCoordinate(value: Float) = value.isFinite() && value in 0f..MAX_COORD

/** evaluateJavascript returns JSON; accept only the three scalar values in this query's schema. */
internal fun parseScrollUpResult(raw: String?): ScrollUpResult? {
    if (raw == null || raw.length > MAX_RESULT_LENGTH) return null
    return when (raw) {
        "true" -> ScrollUpResult.Yes
        "false" -> ScrollUpResult.No
        "\"unknown\"" -> ScrollUpResult.Unknown
        else -> null
    }
}

private const val MAX_COORD = 1_000_000f
private const val MAX_RESULT_LENGTH = 16

// Coordinates are CSS pixels. Follow open shadows and same-origin frames to the deepest hit, then their ancestors.
private const val SCROLL_UP_AT = """function(x,y){
try {
  let d=document,e=d.elementFromPoint(x,y),parents=[];
  while(e) {
    if(e.shadowRoot){let n=e.shadowRoot.elementFromPoint(x,y);if(n && n!==e){parents.push(e);e=n;continue;}}
    if(e.tagName==='IFRAME') {
      let child;try{child=e.contentDocument;}catch(_){return 'unknown';}
      if(!child || !child.documentElement)return 'unknown';
      const r=e.getBoundingClientRect(); x-=r.left+e.clientLeft; y-=r.top+e.clientTop;
      parents.push(e); d=child; e=d.elementFromPoint(x,y); continue;
    }
    break;
  }
  while(e || parents.length) {
    if(!e){e=parents.pop();continue;}
    const style=e.ownerDocument.defaultView.getComputedStyle(e);
    if(e.scrollTop>0 && /^(auto|scroll|overlay)$/.test(style.overflowY))return true;
    e=e.parentElement || (e.getRootNode().host || null);
  }
  return false;
}catch(_){return 'unknown';}
}"""

// Translate through accessible child frames and open shadow roots. Inaccessible frames use their own rectangle.
// Clip at every frame and at the outer viewport; only a null result means no visible focused element.
private const val FOCUSED_ELEMENT_BOUNDS = """function(){
try {
  function parent(e){return e.parentElement || (e.getRootNode().host || null);}
  function visible(e){
    if(typeof e.checkVisibility==='function'){
      try{if(!e.checkVisibility({visibilityProperty:true,opacityProperty:true}))return false;}catch(_){}
    }
    for(let p=e,n=0;p && n<64;p=parent(p),n++){
      let s=p.ownerDocument.defaultView.getComputedStyle(p);
      if(s.display==='none' || (p===e && s.visibility!=='visible') || Number(s.opacity)===0)return false;
    }
    return true;
  }
  function hasBox(e){let r=e.getBoundingClientRect();return e.getClientRects().length && r.width>0 && r.height>0;}
  let d=document,e=d.activeElement,ox=0,oy=0;
  let clip=[0,0,window.innerWidth,window.innerHeight];
  function clipped(box){
    let r=box.getBoundingClientRect();
    let rect=[Math.max(r.left+ox,clip[0]),Math.max(r.top+oy,clip[1]),
              Math.min(r.right+ox,clip[2]),Math.min(r.bottom+oy,clip[3])];
    for(let p=parent(box),n=0;p && n<64;p=parent(p),n++){
      let style=p.ownerDocument.defaultView.getComputedStyle(p),pr=p.getBoundingClientRect();
      if(/^(hidden|clip|auto|scroll|overlay)$/.test(style.overflowX)){
        rect[0]=Math.max(rect[0],pr.left+ox);rect[2]=Math.min(rect[2],pr.right+ox);
      }
      if(/^(hidden|clip|auto|scroll|overlay)$/.test(style.overflowY)){
        rect[1]=Math.max(rect[1],pr.top+oy);rect[3]=Math.min(rect[3],pr.bottom+oy);
      }
    }
    return rect;
  }
  function area(r){return Math.max(0,r[2]-r[0])*Math.max(0,r[3]-r[1]);}
  function target(e){
    if(visible(e) && hasBox(e))return e;
    let label=e.labels && e.labels[0];
    if(label && visible(label) && hasBox(label))return label;
    for(let p=parent(e),n=0;p && n<64;p=parent(p),n++){
      if(p===p.ownerDocument.body || p===p.ownerDocument.documentElement)return null;
      if(visible(p) && hasBox(p)){
        if(area(clipped(p))>window.innerWidth*window.innerHeight*0.6)return null;
        return p;
      }
    }
    return null;
  }
  for(let depth=0;depth<16;depth++) {
    if(!e || e===d.body || e===d.documentElement)return null;
    if(e.shadowRoot && e.shadowRoot.activeElement){e=e.shadowRoot.activeElement;continue;}
    let box=target(e);if(!box)return null;
    let r=box.getBoundingClientRect(),rect=clipped(box);
    if(rect[2]<=rect[0] || rect[3]<=rect[1])return null;
    if(e.tagName==='IFRAME' && box===e) {
      let child;try{child=e.contentDocument;}catch(_){return [rect,[]];}
      if(!child || !child.documentElement)return [rect,[]];
      clip=rect;ox+=r.left+e.clientLeft;oy+=r.top+e.clientTop;d=child;e=d.activeElement;
      if(!e || e===d.body || e===d.documentElement)return [rect,[]];
      continue;
    }
    // A block element's client rect is its block, not its wrapped text. Range geometry is read-only;
    // traverse a bounded number of text nodes without reading or returning their contents.
    let lines=[],walker=box.ownerDocument.createTreeWalker(box,4),node;
    for(let n=0;n<128 && lines.length<8 && (node=walker.nextNode());n++){
      let range=box.ownerDocument.createRange();range.selectNodeContents(node);
      let rects=range.getClientRects();
      for(let i=0;i<rects.length && lines.length<8;i++){
        let q=rects[i],line=[Math.max(q.left+ox,rect[0]),Math.max(q.top+oy,rect[1]),
                            Math.min(q.right+ox,rect[2]),Math.min(q.bottom+oy,rect[3])];
        if(line[2]>line[0] && line[3]>line[1])lines.push(line);
      }
    }
    if(lines.length){
      let union=[Math.min(...lines.map(x=>x[0])),Math.min(...lines.map(x=>x[1])),
                 Math.max(...lines.map(x=>x[2])),Math.max(...lines.map(x=>x[3]))];
      let textArea=area(union),style=box.ownerDocument.defaultView.getComputedStyle(box);
      if(style.backgroundImage && style.backgroundImage!=='none' && area(rect)>textArea)return [rect,[]];
      let elements=box.ownerDocument.createTreeWalker(box,1),item=box;
      for(let n=0;n<32 && item;n++,item=elements.nextNode()){
        if(/^(IMG|PICTURE|VIDEO|CANVAS|SVG)$/.test(item.tagName.toUpperCase()) && visible(item)){
          let m=clipped(item),inside=[Math.max(m[0],rect[0]),Math.max(m[1],rect[1]),
                                      Math.min(m[2],rect[2]),Math.min(m[3],rect[3])];
          if(area(inside)>textArea)return [rect,[]];
        }
      }
    }
    return [rect,lines];
  }
  return 'invalid';
}catch(_){return 'invalid';}
}"""

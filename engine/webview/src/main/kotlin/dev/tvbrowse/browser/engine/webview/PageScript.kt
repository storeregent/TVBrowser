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
  let d=document,e=d.activeElement,ox=0,oy=0;
  let clip=[0,0,window.innerWidth,window.innerHeight];
  for(let depth=0;depth<16;depth++) {
    if(!e || e===d.body || e===d.documentElement)return null;
    let w=e.ownerDocument.defaultView,s=w.getComputedStyle(e),r=e.getBoundingClientRect();
    if(s.display==='none' || s.visibility!=='visible' || Number(s.opacity)===0 ||
       !e.getClientRects().length || r.width<=0 || r.height<=0)return null;
    let rect=[r.left+ox,r.top+oy,r.right+ox,r.bottom+oy];
    rect=[Math.max(rect[0],clip[0]),Math.max(rect[1],clip[1]),
          Math.min(rect[2],clip[2]),Math.min(rect[3],clip[3])];
    if(rect[2]<=rect[0] || rect[3]<=rect[1])return null;
    if(e.shadowRoot && e.shadowRoot.activeElement){e=e.shadowRoot.activeElement;continue;}
    if(e.tagName==='IFRAME') {
      let child;try{child=e.contentDocument;}catch(_){return rect;}
      if(!child || !child.documentElement)return rect;
      clip=rect;ox+=r.left+e.clientLeft;oy+=r.top+e.clientTop;d=child;e=d.activeElement;
      if(!e || e===d.body || e===d.documentElement)return rect;
      continue;
    }
    return rect;
  }
  return 'invalid';
}catch(_){return 'invalid';}
}"""

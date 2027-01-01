package com.kindafox.app.data

import org.json.JSONObject

/**
 * Builds the Firefox OS compatibility JavaScript injected into web apps.
 *
 * The script is idempotent, defensive (every path is try/catch wrapped), and is
 * injected at document-start when possible and again on page start as a fallback.
 * Nothing here grants real telephony, SMS, Bluetooth or push privileges — those
 * APIs are reported as unsupported in the Compatibility settings screen.
 */
object CompatShims {

    fun buildScript(settings: KindaSettings, appName: String, entryPoint: String): String {
        val appJson = JSONObject()
            .put("name", appName)
            .put("entryPoint", entryPoint)
            .toString()
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", " ")
        val sb = StringBuilder()
        sb.append("(function(){ if(window.__kindaFoxShimmed){return;} window.__kindaFoxShimmed=true;\n")
        sb.append("var KF_APP='").append(appJson).append("';\n")
        sb.append("var KF_APP_OBJ={}; try{KF_APP_OBJ=JSON.parse(KF_APP);}catch(e){}\n")
        sb.append("""
            try{
              window.addEventListener('error',function(ev){
                try{ console.error('[KindaFox] '+(ev.message||'error')+' @ '+(ev.filename||'')+':'+(ev.lineno||'?')); }catch(e){}
              });
            }catch(e){}
            """.trimIndent()).append("\n")

        if (settings.compatibilityMaster && settings.shimMozApps) {
            sb.append("""
            try{
              if(!navigator.mozApps){
                var makeRequest=function(result){ var r={result:result,error:null,onsuccess:null,onerror:null}; try{ Promise.resolve(result).then(function(v){ r.result=v; if(r.onsuccess){r.onsuccess({target:r});} }, function(err){ r.error=err; if(r.onerror){r.onerror({target:r});} }); }catch(e){} return r; };
                navigator.mozApps={
                  getSelf:function(){ return makeRequest({manifest:{name:KF_APP_OBJ.name||document.title||'App', launch_path:KF_APP_OBJ.entryPoint||''}, origin:location.origin, installOrigin:location.origin, receipt:null}); },
                  checkInstalled:function(url){ return makeRequest({installed:true, url:url||location.href}); },
                  install:function(url, manifest){ return makeRequest({name:KF_APP_OBJ.name||'App', url:url||location.href}); },
                  getInstalled:function(){ return makeRequest([].slice.call(document.querySelectorAll('a')).map(function(a){return {name:a.textContent||a.href, url:a.href};})); },
                  clearAllData:function(){ return makeRequest(true); }
                };
              }
            }catch(e){}
            """.trimIndent()).append("\n")
        }

        if (settings.compatibilityMaster && settings.shimOrientationLock) {
            sb.append("""
            try{
              if(window.screen && screen.orientation && !screen.orientation.lock){
                screen.orientation.lock=function(){ return Promise.resolve(); };
              }
            }catch(e){}
            """.trimIndent()).append("\n")
        }

        if (settings.compatibilityMaster && settings.shimWakeLock) {
            sb.append("""
            try{
              if(!navigator.wakeLock){
                navigator.wakeLock={ request:function(){ return Promise.resolve({addEventListener:function(){}, release:function(){ return Promise.resolve(); }, released:false, type:'screen'}); } };
              }
            }catch(e){}
            """.trimIndent()).append("\n")
        }

        if (settings.compatibilityMaster && settings.shimGamepad) {
            sb.append("""
            try{
              if(!navigator.mozGamepad){
                navigator.mozGamepad=function(index){ if(navigator.getGamepads){ var pads=navigator.getGamepads(); return pads[index||0]||null; } return null; };
              }
            }catch(e){}
            """.trimIndent()).append("\n")
        }

        if (!settings.vibrationSupport) {
            sb.append("""
            try{
              Object.defineProperty(navigator,'vibrate',{value:function(){return false;},configurable:true,writable:true});
            }catch(e){ try{ navigator.vibrate=function(){return false;}; }catch(e2){} }
            """.trimIndent()).append("\n")
        }

        if (settings.audioPlayback == AudioPlayback.BLOCK) {
            sb.append("""
            try{
              if(window.HTMLMediaElement){
                HTMLMediaElement.prototype.play=function(){ return Promise.reject(new Error('Media playback blocked by KindaFox setting')); };
              }
            }catch(e){}
            """.trimIndent()).append("\n")
        }

        sb.append("})();")
        return sb.toString()
    }

    /** CSS injected when the user turns the tap highlight off. */
    fun tapHighlightCss(): String =
        "*{-webkit-tap-highlight-color:transparent !important;}"
}

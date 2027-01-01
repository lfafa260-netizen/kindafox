package com.kindafox.app.data

import org.json.JSONObject

/**
 * Builds the Firefox OS compatibility JavaScript injected into web apps.
 *
 * Based on the archived MDN Firefox OS documentation:
 *  - Packaged apps are a zip with manifest.webapp at the root; resources are
 *    served from the app origin (app://<id>/), with internal paths absolute
 *    from that origin. KindaFox mirrors this with https://<appId>.kindafox/.
 *  - navigator.mozApps: getSelf()/checkInstalled() return a DOMRequest whose
 *    result is the App object {manifest, origin, installOrigin, manifestURL,
 *    installTime, receipts, launch()}; packaged installs use installPackage().
 *  - screen.mozLockOrientation(orientation|string[]) returns a BOOLEAN
 *    (legacy FxOS API), unlike the modern Screen Orientation promise API.
 *  - Power API: navigator.mozPower + navigator.requestWakeLock(topic)
 *    returning {topic, unlock()}.
 *  - Settings API: navigator.mozSettings.createLock().get/set DOMRequests.
 *
 * The script is idempotent and defensive (every path is try/catch wrapped,
 * missing APIs are only added, native ones are never broken). It is injected
 * at document-start when possible and again on page start as a fallback.
 * Nothing here grants real telephony, SMS, Bluetooth or push privileges —
 * those are reported as unsupported in the Compatibility settings screen.
 */
object CompatShims {

    fun buildScript(
        settings: KindaSettings,
        appName: String,
        entryPoint: String,
        orientation: String? = null,
        fullscreen: Boolean = false,
        /** Icon path absolute from the app origin, e.g. "/img/logo-128.png". */
        iconPath: String? = null,
        installedAt: Long = 0L,
        /** launch_path absolute from the app origin, e.g. "/index.html". */
        launchPath: String? = null
    ): String {
        val appJson = JSONObject()
            .put("name", appName)
            .put("entryPoint", entryPoint)
            .put("launchPath", launchPath ?: ("/" + entryPoint.substringAfterLast('/')))
            .put("fullscreen", fullscreen)
            .put("installedAt", installedAt)
        if (!orientation.isNullOrBlank()) appJson.put("orientation", orientation)
        if (!iconPath.isNullOrBlank()) appJson.put("icon", iconPath)
        val appJsonStr = appJson.toString()
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", " ")
        val sb = StringBuilder()
        sb.append("(function(){ if(window.__kindaFoxShimmed){return;} window.__kindaFoxShimmed=true;\n")
        sb.append("var KF_APP='").append(appJsonStr).append("';\n")
        sb.append("var KF_APP_OBJ={}; try{KF_APP_OBJ=JSON.parse(KF_APP);}catch(e){}\n")
        sb.append("""
            try{
              window.addEventListener('error',function(ev){
                try{ console.error('[KindaFox] '+(ev.message||'error')+' @ '+(ev.filename||'')+':'+(ev.lineno||'?')); }catch(e){}
              });
            }catch(e){}
            var KF_makeRequest=function(result){
              var r={result:result,error:null,onsuccess:null,onerror:null,
                     addEventListener:function(t,fn){ if(t==='success') r._success=fn; else if(t==='error') r._error=fn; }};
              try{ Promise.resolve(result).then(function(v){ r.result=v; var ev={target:r}; if(r.onsuccess)r.onsuccess(ev); if(r._success)r._success.call(r,ev); }, function(err){ r.error=err; var ev={target:r}; if(r.onerror)r.onerror(ev); if(r._error)r._error.call(r,ev); }); }catch(e){}
              return r;
            };
            var KF_MANIFEST={name:KF_APP_OBJ.name||document.title||'App', launch_path:KF_APP_OBJ.launchPath||'/', type:'web'};
            if(KF_APP_OBJ.orientation){ KF_MANIFEST.orientation=[KF_APP_OBJ.orientation]; }
            if(KF_APP_OBJ.fullscreen){ KF_MANIFEST.fullscreen=true; }
            if(KF_APP_OBJ.icon){ KF_MANIFEST.icons={'128':KF_APP_OBJ.icon}; }
            var KF_SELF={manifest:KF_MANIFEST, origin:location.origin, installOrigin:location.origin,
              manifestURL:location.origin+'/manifest.webapp', installTime:KF_APP_OBJ.installedAt||0,
              receipts:[], categories:[],
              launch:function(){ try{ location.reload(); }catch(e){} },
              clearAppData:function(){ return KF_makeRequest(true); }};
            """.trimIndent()).append("\n")

        if (settings.compatibilityMaster && settings.shimMozApps) {
            sb.append("""
            try{
              if(!navigator.mozApps){
                navigator.mozApps={
                  getSelf:function(){ return KF_makeRequest(KF_SELF); },
                  checkInstalled:function(url){ return KF_makeRequest(KF_SELF); },
                  install:function(url, params){ return KF_makeRequest(KF_SELF); },
                  installPackage:function(url, params){ return KF_makeRequest(KF_SELF); },
                  getInstalled:function(){ return KF_makeRequest([KF_SELF]); },
                  clearAllData:function(){ return KF_makeRequest(true); },
                  mgmt:{
                    getAll:function(){ return KF_makeRequest([KF_SELF]); },
                    watchUpdates:function(){},
                    clearWatch:function(){}
                  },
                  oninstall:null,
                  onuninstall:null
                };
              }
            }catch(e){}
            """.trimIndent()).append("\n")
        }

        if (settings.compatibilityMaster) {
            // Legacy Firefox OS aliases (documented FxOS APIs). Only added when
            // missing; every one is exception-wrapped because a throwing shim
            // would be worse than no shim.
            sb.append("""
            try{
              // Screen orientation legacy lock (boolean return, string or array arg)
              if(window.screen){
                var kfLock=function(o){
                  try{ if(screen.orientation&&screen.orientation.lock){ var p=screen.orientation.lock(Array.isArray(o)?o[0]:o); if(p&&p.catch)p.catch(function(){}); } }catch(e){}
                  return true;
                };
                try{ if(!screen.mozLockOrientation) screen.mozLockOrientation=kfLock; }catch(e){}
                try{ if(!screen.lockOrientation) screen.lockOrientation=kfLock; }catch(e){}
                var kfUnlock=function(){ try{ if(screen.orientation&&screen.orientation.unlock) screen.orientation.unlock(); }catch(e){} };
                try{ if(!screen.mozUnlockOrientation) screen.mozUnlockOrientation=kfUnlock; }catch(e){}
                try{ if(!screen.unlockOrientation) screen.unlockOrientation=kfUnlock; }catch(e){}
                window.addEventListener('orientationchange',function(){
                  try{ window.dispatchEvent(new Event('mozorientationchange')); }catch(e){}
                });
              }
            }catch(e){}
            try{
              // Fullscreen legacy aliases + event bridge
              if(window.HTMLElement && !HTMLElement.prototype.mozRequestFullScreen){
                HTMLElement.prototype.mozRequestFullScreen=function(){
                  try{ var p=this.requestFullscreen&&this.requestFullscreen(); if(p&&p.catch)p.catch(function(){}); }catch(e){}
                };
              }
              if(document.documentElement && !document.documentElement.mozRequestFullScreen && HTMLElement.prototype.mozRequestFullScreen){
                document.documentElement.mozRequestFullScreen=HTMLElement.prototype.mozRequestFullScreen;
              }
              try{ Object.defineProperty(document,'mozFullScreenEnabled',{get:function(){return !!document.fullscreenEnabled;},configurable:true}); }catch(e){}
              try{ Object.defineProperty(document,'mozFullScreenElement',{get:function(){return document.fullscreenElement||null;},configurable:true}); }catch(e){}
              try{ Object.defineProperty(document,'mozFullScreen',{get:function(){return !!document.fullscreenElement;},configurable:true}); }catch(e){}
              try{ Object.defineProperty(document,'mozPointerLockElement',{get:function(){return document.pointerLockElement||null;},configurable:true}); }catch(e){}
              document.addEventListener('fullscreenchange',function(){ try{ document.dispatchEvent(new Event('mozfullscreenchange')); }catch(e){} });
              document.addEventListener('fullscreenerror',function(){ try{ document.dispatchEvent(new Event('mozfullscreenerror')); }catch(e){} });
              if(window.HTMLElement && !HTMLElement.prototype.mozRequestPointerLock){
                HTMLElement.prototype.mozRequestPointerLock=function(){ try{ this.requestPointerLock&&this.requestPointerLock(); }catch(e){} };
              }
            }catch(e){}
            try{
              // mozIndexedDB alias (old FxOS code) + minimum appcache stub
              if(!window.mozIndexedDB && window.indexedDB){ window.mozIndexedDB=window.indexedDB; }
              if(!window.applicationCache){
                window.applicationCache={status:0,UNCACHED:0,IDLE:1,CHECKING:2,DOWNLOADING:3,UPDATING:4,CACHED:5,
                  addEventListener:function(){},removeEventListener:function(){},
                  update:function(cb){ if(cb)cb(); },abort:function(){},swapCache:function(){}};
              }
            }catch(e){}
            try{
              // Legacy Battery API: FxOS navigator.battery was a Promise
              if(!navigator.battery){
                var kfBattery=navigator.getBattery?navigator.getBattery():Promise.resolve({level:1,charging:true,chargingTime:0,dischargingTime:Infinity,addEventListener:function(){},removeEventListener:function(){}});
                try{ Object.defineProperty(navigator,'battery',{value:kfBattery,configurable:true}); }catch(e){ try{ navigator.battery=kfBattery; }catch(e2){} }
              }
            }catch(e){}
            try{
              if(!window.mozRequestAnimationFrame) window.mozRequestAnimationFrame=window.requestAnimationFrame?window.requestAnimationFrame.bind(window):window.setTimeout;
              if(!window.mozCancelAnimationFrame) window.mozCancelAnimationFrame=window.cancelAnimationFrame?window.cancelAnimationFrame.bind(window):window.clearTimeout;
            }catch(e){}
            try{
              // Settings API stub (DOMRequest style)
              if(!navigator.mozSettings){
                navigator.mozSettings={createLock:function(){return {
                  get:function(k){ var r={}; r[k]=null; return KF_makeRequest(r); },
                  set:function(o){ return KF_makeRequest(true); }
                };}};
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
              // FxOS Power API: navigator.requestWakeLock(topic) -> {topic, unlock()}
              // plus navigator.mozPower PowerManager stub.
              var kfWakeFn=function(topic){ return {topic:topic||'screen', unlock:function(){}}; };
              if(!navigator.requestWakeLock){ try{ navigator.requestWakeLock=kfWakeFn; }catch(e){} }
              if(!navigator.mozWakeLock){ try{ navigator.mozWakeLock=kfWakeFn; }catch(e){} }
              if(!navigator.wakeLock){
                navigator.wakeLock={ request:function(){ return Promise.resolve({addEventListener:function(){}, release:function(){ return Promise.resolve(); }, released:false, type:'screen'}); } };
              }
              if(!navigator.mozPower){
                navigator.mozPower={
                  cpuSleepAllowed:true,
                  screenEnabled:true,
                  screenBrightness:1.0,
                  addWakeLockListener:function(){},
                  removeWakeLockListener:function(){},
                  powerOff:function(){},
                  screen:{brightness:1.0, screenEnabled:true, brightnessNormal:1.0, brightnessMin:0.0, brightnessMax:1.0}
                };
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
              // Bridge standard gamepad events to the legacy Moz* names.
              if(navigator.getGamepads){
                var kfPadSeen={};
                setInterval(function(){
                  try{
                    var pads=navigator.getGamepads();
                    for(var i=0;i<pads.length;i++){
                      var gp=pads[i]; var key='pad'+i;
                      if(gp&&!kfPadSeen[key]){ kfPadSeen[key]=true; try{ var ev=new Event('MozGamepadConnected'); ev.gamepad=gp; window.dispatchEvent(ev); }catch(e){} }
                      else if(!gp&&kfPadSeen[key]){ kfPadSeen[key]=false; try{ var ev2=new Event('MozGamepadDisconnected'); ev2.gamepad=gp; window.dispatchEvent(ev2); }catch(e){} }
                    }
                  }catch(e){}
                },500);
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

package com.zimahub.launcher;

import java.util.*;

/** Pure Java catalogue: explicit, reviewed adapters plus generic Android VIEW. */
final class EmulatorProfiles {
    static final class Spec {
        final String name, extensions, activity, action, extra; final boolean data;
        Spec(String n,String e,String a,String act,String x,boolean d){name=n;extensions=e;activity=a;action=act;extra=x;data=d;}
    }
    static final String VIEW="android.intent.action.VIEW", MAIN="android.intent.action.MAIN";
    static Spec forPackage(String p){
        if(p.startsWith("org.ppsspp.ppsspp")) return new Spec("PSP","iso,cso,pbp,chd,zso","org.ppsspp.ppsspp.PpssppActivity",VIEW,"",true);
        if(p.equals("org.dolphinemu.dolphinemu")) return new Spec("GameCube / Wii","iso,gcm,gcz,rvz,wia,wbfs,ciso,wad,dol","org.dolphinemu.dolphinemu.ui.main.MainActivity",MAIN,"AutoStartFile",false);
        if(p.equals("com.github.stenzek.duckstation")) return new Spec("PS1","chd,cue,pbp,iso,m3u",p+".EmulationActivity",MAIN,"bootPath",false);
        if(p.equals("xyz.aethersx2.android")||p.equals("xyz.aethersx2.custom")) return new Spec("PS2","iso,chd,cso,gz",p+".EmulationActivity",MAIN,"bootPath",false);
        if(p.equals("xyz.aethersx2.tturnip")||p.equals("xyz.aethersx2.cturnip")) return new Spec("PS2","iso,chd,cso,gz","xyz.aethersx2.android.EmulationActivity",MAIN,"bootPath",false);
        if(p.equals("io.recompiled.redream")) return new Spec("Dreamcast","chd,gdi,cdi",p+".MainActivity",VIEW,"",true);
        if(p.equals("com.flycast.emulator")) return new Spec("Dreamcast","chd,gdi,cdi",p+".MainActivity",VIEW,"",true);
        return null;
    }
    static boolean complex(String p){return p.toLowerCase(Locale.ROOT).matches(".*(vita3k|scummvm|retroarch).*");}
    static String normalize(String s){LinkedHashSet<String> out=new LinkedHashSet<>();for(String x:s.toLowerCase(Locale.ROOT).split("[,;\\s]+")){x=x.replaceFirst("^\\.","");if(x.matches("[a-z0-9]{1,12}"))out.add(x);}return String.join(",",out);}
    static boolean matches(String name,String extensions){int i=name.lastIndexOf('.');return i>=0&&Arrays.asList(extensions.split(",")).contains(name.substring(i+1).toLowerCase(Locale.ROOT));}
}

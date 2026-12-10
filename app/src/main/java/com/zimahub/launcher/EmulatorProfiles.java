package com.zimahub.launcher;

import java.util.*;

/** Pure Java catalogue: explicit, reviewed adapters plus generic Android VIEW. */
final class EmulatorProfiles {
    static final class Spec {
        final String name, extensions, activity, action, extra; final boolean data;
        Spec(String n,String e,String a,String act,String x,boolean d){name=n;extensions=e;activity=a;action=act;extra=x;data=d;}
    }
    static final String VIEW="android.intent.action.VIEW", MAIN="android.intent.action.MAIN";
    static final String[] KNOWN_PACKAGES={"org.ppsspp.ppsspp","org.ppsspp.ppssppgold","org.ppsspp.ppsspplegacy","org.dolphinemu.dolphinemu","com.github.stenzek.duckstation","xyz.aethersx2.android","xyz.aethersx2.custom","xyz.aethersx2.tturnip","xyz.aethersx2.cturnip","io.recompiled.redream","com.flycast.emulator"};
    // Library formats, not a promise that every emulator version can boot each file.
    static final String ARCHIVES="zip,rar";
    static final String PSP_EXT="iso,cso,pbp,chd,elf,prx,"+ARCHIVES;
    static final String DOLPHIN_EXT="iso,gcm,gcz,rvz,wia,wbfs,ciso,wad,dol,elf,bin,tgc,nfs,m3u,m3u8,"+ARCHIVES;
    static final String PS1_EXT="chd,cue,bin,img,iso,ecm,mds,mdf,ccd,pbp,m3u,exe,psexe,"+ARCHIVES;
    static final String PS2_EXT="iso,chd,cso,zso,gz,bin,img,mdf,nrg,elf,"+ARCHIVES;
    static final String REDREAM_EXT="chd,gdi,cdi,cue,"+ARCHIVES;
    static final String FLYCAST_EXT="chd,gdi,cdi,cue,m3u,elf,7z,"+ARCHIVES;
    static String extension(String name){int i=name.lastIndexOf('.');return i<0?"":name.substring(i+1).toLowerCase(Locale.ROOT);}
    static boolean archive(String name){String x=extension(name);return x.equals("zip")||x.equals("rar");}
    // Refresh known profiles on upgrade, including previously saved platform records.
    static String currentExtensions(String pkg,String saved){if(pkg.isEmpty())return PSP_EXT;Spec spec=forPackage(pkg);return spec==null?normalize(saved+","+ARCHIVES):spec.extensions;}
    static boolean isPsp(String p){return p.equals("org.ppsspp.ppsspp")||p.equals("org.ppsspp.ppssppgold")||p.equals("org.ppsspp.ppsspplegacy");}
    // Empty package is the original automatic PPSSPP profile, never a generic app.
    static int format(String p){return p.isEmpty()||isPsp(p)?0:p.equals("org.dolphinemu.dolphinemu")?1:-1;}
    static boolean sameFamily(String a,String b){return a.equals(b)||(format(a)>=0&&format(a)==format(b));}
    static boolean nameAllowed(String name,String pkg){String n=name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");if(n.equals("psp")||n.equals("ppsspp")||n.equals("ppssppgold")||n.equals("playstationportable"))return format(pkg)==0;if(n.equals("dolphin")||n.equals("gamecube")||n.equals("wii")||n.equals("nintendogamecube")||n.equals("gamecubewii"))return format(pkg)==1;return true;}
    static String restrictExtensions(String pkg,String requested){String allowed=pkg.isEmpty()?PSP_EXT:forPackage(pkg)!=null?forPackage(pkg).extensions:null;if(allowed==null)return normalize(requested+","+ARCHIVES);ArrayList<String> out=new ArrayList<>();for(String x:normalize(requested).split(","))if(Arrays.asList(allowed.split(",")).contains(x))out.add(x);return String.join(",",out);}
    static Spec forPackage(String p){
        if(isPsp(p)) return new Spec("PSP",PSP_EXT,"org.ppsspp.ppsspp.PpssppActivity",VIEW,"",true);
        if(p.equals("org.dolphinemu.dolphinemu")) return new Spec("GameCube / Wii",DOLPHIN_EXT,"org.dolphinemu.dolphinemu.ui.main.MainActivity",MAIN,"AutoStartFile",false);
        if(p.equals("com.github.stenzek.duckstation")) return new Spec("PS1",PS1_EXT,p+".EmulationActivity",MAIN,"bootPath",false);
        if(p.equals("xyz.aethersx2.android")||p.equals("xyz.aethersx2.custom")) return new Spec("PS2",PS2_EXT,p+".EmulationActivity",MAIN,"bootPath",false);
        if(p.equals("xyz.aethersx2.tturnip")||p.equals("xyz.aethersx2.cturnip")) return new Spec("PS2",PS2_EXT,"xyz.aethersx2.android.EmulationActivity",MAIN,"bootPath",false);
        if(p.equals("io.recompiled.redream")) return new Spec("Dreamcast",REDREAM_EXT,p+".MainActivity",VIEW,"",true);
        if(p.equals("com.flycast.emulator")) return new Spec("Dreamcast",FLYCAST_EXT,p+".MainActivity",VIEW,"",true);
        return null;
    }
    static boolean complex(String p){return p.toLowerCase(Locale.ROOT).matches(".*(vita3k|scummvm|retroarch).*");}
    static String normalize(String s){LinkedHashSet<String> out=new LinkedHashSet<>();for(String x:s.toLowerCase(Locale.ROOT).split("[,;\\s]+")){x=x.replaceFirst("^\\.","");if(x.matches("[a-z0-9]{1,12}"))out.add(x);}return String.join(",",out);}
    static boolean matches(String name,String extensions){int i=name.lastIndexOf('.');return i>=0&&Arrays.asList(extensions.split(",")).contains(name.substring(i+1).toLowerCase(Locale.ROOT));}
}

package com.zimahub.launcher;
public final class EmulatorProfilesTest {
    static void check(boolean value,String label){if(!value)throw new AssertionError(label);System.out.println("PASS "+label);}
    public static void main(String[] args){
        check(EmulatorProfiles.sameFamily("", "org.ppsspp.ppssppgold"),"automatic PSP and Gold count as same family");
        check(!EmulatorProfiles.sameFamily("", "org.dolphinemu.dolphinemu"),"PSP and Dolphin distinct");
        check(!EmulatorProfiles.nameAllowed("Dolphin","org.ppsspp.ppsspp")&&!EmulatorProfiles.nameAllowed("PSP","org.dolphinemu.dolphinemu"),"reserved names reject swapped emulators");
        check(EmulatorProfiles.restrictExtensions("org.dolphinemu.dolphinemu","iso,pbp,cso,gcm").equals("iso,gcm"),"Dolphin extension restrictions");
        check(EmulatorProfiles.restrictExtensions("","iso,gcm,pbp").equals("iso,pbp"),"PSP extension restrictions");
        check(EmulatorProfiles.normalize(".ISO, chd; iso PBP .bad-ext").equals("iso,chd,pbp"),"extensions normalized and deduplicated");
        check(EmulatorProfiles.matches("Example.CHD","iso,chd")&&!EmulatorProfiles.matches("Example.chd.zip","iso,chd"),"case insensitive final extension");
        check(!EmulatorProfiles.matches("README","iso,chd"),"extensionless files ignored");
        check(EmulatorProfiles.forPackage("org.ppsspp.ppssppgold").data,"PPSSPP Gold uses data URI");
        check(EmulatorProfiles.forPackage("org.dolphinemu.dolphinemu").extra.equals("AutoStartFile"),"Dolphin adapter");
        check(EmulatorProfiles.forPackage("com.github.stenzek.duckstation").extra.equals("bootPath"),"DuckStation adapter");
        check(EmulatorProfiles.forPackage("xyz.aethersx2.android").extra.equals("bootPath"),"AetherSX2 / NetherSX2 adapter");
        check(EmulatorProfiles.forPackage("xyz.aethersx2.tturnip").activity.equals("xyz.aethersx2.android.EmulationActivity"),"Turnip adapter component");
        check(EmulatorProfiles.forPackage("io.recompiled.redream").data&&EmulatorProfiles.forPackage("com.flycast.emulator").data,"Redream / Flycast URI adapters");
        check(EmulatorProfiles.complex("org.vita3k.emulator")&&EmulatorProfiles.complex("org.scummvm.scummvm")&&EmulatorProfiles.complex("com.retroarch.aarch64"),"special integrations excluded");
        check(EmulatorProfiles.forPackage("example.unknown")==null&&!EmulatorProfiles.complex("example.unknown"),"unknown uses generic intent discovery");
        for(String pkg:EmulatorProfiles.KNOWN_PACKAGES){String ext=EmulatorProfiles.currentExtensions(pkg,"iso");check(EmulatorProfiles.matches("game.ZIP",ext)&&EmulatorProfiles.matches("game.RAR",ext),"archives allowed: "+pkg);}
        String psp=EmulatorProfiles.currentExtensions("","iso,cso");
        check(EmulatorProfiles.matches("homebrew.ELF",psp)&&EmulatorProfiles.matches("game.prx",psp)&&EmulatorProfiles.matches("game.chd",psp),"saved PSP profile upgraded automatically");
        check(!EmulatorProfiles.matches("game.gcm",psp)&&!EmulatorProfiles.matches("game.gdi",psp)&&!EmulatorProfiles.matches("game.apk",psp),"PSP rejects other extensions");
        String dolphin=EmulatorProfiles.currentExtensions("org.dolphinemu.dolphinemu","iso");
        check(!EmulatorProfiles.matches("game.prx",dolphin)&&!EmulatorProfiles.matches("game.pbp",dolphin)&&EmulatorProfiles.matches("game.elf",dolphin),"Dolphin whitelist");
        check(EmulatorProfiles.matches("game.ccd",EmulatorProfiles.PS1_EXT)&&EmulatorProfiles.matches("game.cue",EmulatorProfiles.PS1_EXT)&&!EmulatorProfiles.matches("game.gcz",EmulatorProfiles.PS1_EXT),"PS1 whitelist");
        check(EmulatorProfiles.matches("game.zso",EmulatorProfiles.PS2_EXT)&&EmulatorProfiles.matches("game.bin",EmulatorProfiles.PS2_EXT)&&!EmulatorProfiles.matches("game.gdi",EmulatorProfiles.PS2_EXT),"PS2 whitelist");
        check(EmulatorProfiles.matches("game.cue",EmulatorProfiles.REDREAM_EXT)&&EmulatorProfiles.matches("game.m3u",EmulatorProfiles.FLYCAST_EXT)&&!EmulatorProfiles.matches("game.pbp",EmulatorProfiles.FLYCAST_EXT),"Dreamcast whitelists");
        check(EmulatorProfiles.currentExtensions("example.unknown","nes, .fds").equals("nes,fds,zip,rar"),"legacy generic profile preserves custom extensions and adds archives");
        check(EmulatorProfiles.currentExtensions("org.dolphinemu.dolphinemu","iso,prx,apk").equals(EmulatorProfiles.DOLPHIN_EXT),"saved incompatible extensions replaced by known whitelist");
    }
}

package com.zimahub.launcher;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Small synthetic disc images; no commercial game assets. Run on standard JDK. */
public class RomArtTest {
    static class Mem implements RomArt.Reader {
        byte[] b; Mem(byte[] b){this.b=b;}
        public long size(){return b.length;}
        public byte[] read(long p,int n)throws IOException{RomArt.bounds(size(),p,n);return Arrays.copyOfRange(b,(int)p,(int)p+n);}
    }
    static void le(byte[] b,int p,int v){ByteBuffer.wrap(b,p,4).order(ByteOrder.LITTLE_ENDIAN).putInt(v);}
    static void be(byte[] b,int p,int v){ByteBuffer.wrap(b,p,4).putInt(v);}
    static void ll(byte[] b,int p,long v){ByteBuffer.wrap(b,p,8).order(ByteOrder.LITTLE_ENDIAN).putLong(v);}
    static void text(byte[] b,int p,String s){byte[] a=s.getBytes(StandardCharsets.US_ASCII);System.arraycopy(a,0,b,p,a.length);}
    static int record(byte[] b,int p,int sector,int size,boolean dir,String name){int n=name.length(),l=33+n+(n%2==0?1:0);b[p]=(byte)l;le(b,p+2,sector);le(b,p+10,size);b[p+25]=(byte)(dir?2:0);b[p+32]=(byte)n;text(b,p+33,name);return l;}
    static byte[] iso(){byte[] b=new byte[24*2048];int p=16*2048;b[p]=1;text(b,p+1,"CD001");record(b,p+156,18,2048,true,"R");record(b,18*2048,19,2048,true,"PSP_GAME");int d=19*2048;d+=record(b,d,20,4,false,"ICON0.PNG;1");d+=record(b,d,21,6,false,"PIC1.PNG;1");record(b,d,22,5,false,"SND0.AT3;1");text(b,20*2048,"ICON");text(b,21*2048,"BANNER");text(b,22*2048,"AUDIO");return b;}
    static byte[] compressed(byte[] src,boolean cso)throws IOException{
        int bs=cso?2048:16384,n=(src.length+bs-1)/bs;int header=cso?24+4*(n+1):32+12*n;byte[] h=new byte[header];ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        for(int i=0;i<n;i++){
            byte[] block=Arrays.copyOfRange(src,i*bs,Math.min(src.length,(i+1)*bs));boolean raw=(i%3==1);
            if(cso)le(h,24+4*i,(header+bytes.size())|(raw?0x80000000:0));else ll(h,32+8*i,(long)bytes.size()|(raw?Long.MIN_VALUE:0));
            if(raw)bytes.write(block);else{Deflater def=new Deflater(6,cso);def.setInput(block);def.finish();byte[] buf=new byte[bs+100];int k=def.deflate(buf);def.end();bytes.write(buf,0,k);}
        }
        if(cso){text(h,0,"CISO");le(h,4,24);ll(h,8,src.length);le(h,16,bs);h[20]=1;le(h,24+4*n,header+bytes.size());}
        else{le(h,0,0xb10bc001);ll(h,8,bytes.size());ll(h,16,src.length);le(h,24,bs);le(h,28,n);}
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(h);bytes.writeTo(out);return out.toByteArray();
    }
    static byte[] gc(){byte[] b=new byte[32768];text(b,0,"GTESTE");be(b,0x1c,0xc2339f3d);be(b,0x424,0x800);be(b,0x428,36);b[0x800]=1;be(b,0x808,2);be(b,0x810,0x4000);be(b,0x814,0x1820);text(b,0x818,"opening.bnr");text(b,0x4000,"BNR1");for(int i=0x4020;i<0x5820;i+=2){b[i]=(byte)0xfc;b[i+1]=0;}return b;}
    static byte[] pbp(){byte[] b=new byte[70];text(b,0,"\u0000PBP");int[] v={40,44,48,48,48,54,59,70};for(int i=0;i<8;i++)le(b,8+4*i,v[i]);text(b,44,"ICON");text(b,48,"BANNER");text(b,54,"AUDIO");return b;}
    static void check(boolean condition,String desc){if(!condition)throw new AssertionError(desc);System.out.println("PASS "+desc);}
    static void pspTest(byte[] b,String type)throws Exception{RomArt.Result a=RomArt.extract(new Mem(b),0);check(Arrays.equals(a.icon,"ICON".getBytes(StandardCharsets.US_ASCII))&&Arrays.equals(a.banner,"BANNER".getBytes(StandardCharsets.US_ASCII))&&Arrays.equals(a.audio,"AUDIO".getBytes(StandardCharsets.US_ASCII)),type+" icon/banner/audio");}
    static void gcTest(byte[] b,String type)throws Exception{RomArt.Result a=RomArt.extract(new Mem(b),1);check(a.gcPixels.length==3072&&a.gcPixels[0]==0xffff0000&&a.gcPixels[3071]==0xffff0000,type+" RGB5A3 banner");}
    public static void main(String[] args)throws Exception{
        pspTest(iso(),"PSP ISO");pspTest(compressed(iso(),true),"PSP CSO");pspTest(pbp(),"PSP PBP");gcTest(gc(),"GameCube GCM");gcTest(compressed(gc(),false),"GameCube GCZ");
        check(RomArt.compatible(new Mem(iso()),0,"psp.iso")&&!RomArt.compatible(new Mem(iso()),1,"psp.iso"),"PSP ISO accepted only by PSP profile");
        check(RomArt.compatible(new Mem(gc()),1,"gc.iso")&&!RomArt.compatible(new Mem(gc()),0,"gc.iso"),"GameCube ISO accepted only by Dolphin profile");
        byte[] wii=new byte[64];be(wii,0x18,0x5d1c9ea3);check(RomArt.compatible(new Mem(wii),1,"wii.iso"),"Wii disc header accepted");
        check(RomArt.compatible(new Mem(compressed(iso(),true)),0,"psp.cso"),"PSP CSO validation");
        byte[] legacy=compressed(iso(),true);le(legacy,4,4096);
        check(RomArt.compatible(new Mem(legacy),0,"legacy.cso"),"CSO v1 with incorrect header size");
        pspTest(legacy,"Legacy CSO v1");
        le(legacy,4,0);legacy[20]=0;
        check(RomArt.compatible(new Mem(legacy),0,"legacy.cso"),"CSO v0 with empty header size");
        byte[] wrong=compressed(gc(),true);le(wrong,4,4096);
        check(!RomArt.compatible(new Mem(wrong),0,"wrong.cso"),"Compressed non-PSP disc still rejected");
        byte[] v2=compressed(iso(),true);v2[20]=2;
        check(!RomArt.compatible(new Mem(v2),0,"v2.cso"),"Unsupported CSO v2 remains rejected");

        check(RomArt.compatible(new Mem(compressed(gc(),false)),1,"gc.gcz"),"GCZ validation");
        check(!RomArt.compatible(new Mem(new byte[128]),0,"fake.iso")&&!RomArt.compatible(new Mem(new byte[128]),1,"fake.iso"),"invalid ISO excluded from both");
        byte[] mips=new byte[64];mips[0]=0x7f;text(mips,1,"ELF");mips[4]=1;mips[5]=1;mips[18]=8;
        byte[] ppc=mips.clone();ppc[5]=2;ppc[18]=0;ppc[19]=20;
        check(RomArt.compatible(new Mem(mips),0,"homebrew.elf")&&!RomArt.compatible(new Mem(mips),1,"homebrew.elf"),"MIPS ELF accepted on PSP, rejected on Dolphin");
        check(RomArt.compatible(new Mem(ppc),1,"homebrew.elf")&&!RomArt.compatible(new Mem(ppc),0,"homebrew.elf"),"PowerPC ELF accepted on Dolphin, rejected on PSP");
        byte[] prx=new byte[64];text(prx,0,"~PSP");check(RomArt.compatible(new Mem(prx),0,"game.prx"),"encrypted PRX signature");
        byte[] zip=new byte[]{80,75,3,4,0,0,0,0};byte[] rar=new byte[]{82,97,114,33,26,7,0};byte[] rar5=new byte[]{82,97,114,33,26,7,1,0};
        for(int kind:new int[]{-1,0,1}){check(RomArt.compatible(new Mem(zip),kind,"game.ZIP")&&RomArt.compatible(new Mem(rar),kind,"game.rar")&&RomArt.compatible(new Mem(rar5),kind,"game.rar"),"ZIP and RAR signatures accepted: "+kind);}
        check(!RomArt.compatible(new Mem(new byte[64]),0,"fake.zip")&&!RomArt.compatible(new Mem(new byte[64]),-1,"fake.rar"),"invalid archive signatures rejected");
        check(!RomArt.compatible(new Mem(iso()),-1,"psp.iso")&&!RomArt.compatible(new Mem(gc()),-1,"gc.iso"),"other profiles reject identified PSP and GC ISO");
        byte[] psx=new byte[64];text(psx,0,"PS-X EXE");check(RomArt.compatible(new Mem(psx),-1,"game.exe")&&!RomArt.compatible(new Mem(new byte[64]),-1,"fake.exe"),"PS1 executable signature checked");
        boolean failed=false;try{RomArt.extract(new Mem(new byte[128]),0);}catch(IOException e){failed=true;}check(failed,"invalid image rejected");
    }
}

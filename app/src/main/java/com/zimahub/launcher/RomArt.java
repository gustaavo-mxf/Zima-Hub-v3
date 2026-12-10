package com.zimahub.launcher;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Bounded random-access extraction: no disc images are copied or modified. */
final class RomArt {
    static final int MAX_ART=8*1024*1024, MAX_DIR=16*1024*1024;
    static final class Result { byte[] icon,banner,audio; int[] gcPixels; String id; }
    interface Reader { long size(); byte[] read(long pos,int len) throws IOException; }
    static final class Raw implements Reader {
        final FileChannel channel; final long length;
        Raw(FileChannel channel) throws IOException {this.channel=channel;length=channel.size();}
        public long size(){return length;}
        public byte[] read(long pos,int len)throws IOException {
            bounds(length,pos,len); ByteBuffer b=ByteBuffer.allocate(len);
            while(b.hasRemaining()){int n=channel.read(b,pos+b.position());if(n<=0)throw new EOFException();}return b.array();
        }
    }
    static void bounds(long size,long pos,int len)throws IOException {if(pos<0||len<0||len>MAX_DIR||pos>size||len>size-pos)throw new IOException("Invalid range");}
    static int le32(byte[] b,int i){return ByteBuffer.wrap(b,i,4).order(ByteOrder.LITTLE_ENDIAN).getInt();}
    static long u32(byte[] b,int i){return le32(b,i)&0xffffffffL;}
    static long le64(byte[] b,int i){return ByteBuffer.wrap(b,i,8).order(ByteOrder.LITTLE_ENDIAN).getLong();}
    static long be32(byte[] b,int i){return ByteBuffer.wrap(b,i,4).getInt()&0xffffffffL;}
    static String ascii(byte[] b,int i,int n){return new String(b,i,n,StandardCharsets.US_ASCII);}
    static int bounded(long n,int limit)throws IOException{if(n<0||n>limit)throw new IOException("Invalid size");return (int)n;}
    static byte[] inflate(byte[] in,int wanted,boolean raw)throws IOException {
        Inflater inflater=new Inflater(raw);try{inflater.setInput(in);byte[] out=new byte[wanted];int count=0;
            while(count<wanted){int n=inflater.inflate(out,count,wanted-count);if(n<=0)break;count+=n;}
            if(count!=wanted)throw new IOException("Short decompression");return out;
        }catch(DataFormatException e){throw new IOException(e);}finally{inflater.end();}
    }
    static final class Blocks implements Reader {
        final Reader raw;final boolean cso;final long length,base,compressed;final int block,count,shift;final byte[] table;
        int cachedIndex=-1;byte[] cached;
        Blocks(Reader raw,boolean cso)throws IOException{
            this.raw=raw;this.cso=cso;byte[] h=raw.read(0,cso?24:32);
            if(cso){
                // Legacy CISO v0/v1 writers may leave header_size unset or incorrect.
                // The actual index starts at byte 24, independent of that field.
                length=le64(h,8);block=bounded(u32(h,16),2*1024*1024);shift=h[21]&255;
                if(!ascii(h,0,4).equals("CISO")||(h[20]&255)>1||shift>20||length<=0||block<2048||(block&(block-1))!=0)throw new IOException("Unsupported CSO");
                count=bounded((length-1)/block+1,2000000);base=0;compressed=raw.size();table=raw.read(24,(count+1)*4);
                long first=pointer(0);if(first<24L+(count+1L)*4||first>compressed)throw new IOException("Invalid CSO index");
            }else{compressed=le64(h,8);length=le64(h,16);block=bounded(u32(h,24),2*1024*1024);count=bounded(u32(h,28),1000000);shift=0;
                if(block<512||length<=0||count!=(length-1)/block+1||compressed<0)throw new IOException("Invalid GCZ");
                base=32L+12L*count;if(base>raw.size()||compressed>raw.size()-base)throw new IOException("Invalid GCZ range");table=raw.read(32,count*8);
            }
        }
        public long size(){return length;}
        long pointer(int i){if(cso)return (u32(table,i*4)&0x7fffffffL)<<shift;return i==count?compressed:le64(table,i*8)&Long.MAX_VALUE;}
        byte[] load(int i)throws IOException{
            if(i==cachedIndex)return cached;long start=pointer(i),end=pointer(i+1);int len=bounded(end-start,MAX_ART);int wanted=(int)Math.min(block,length-(long)i*block);
            boolean plain=cso?(le32(table,i*4)<0):(le64(table,i*8)<0);
            if(start<0||end>compressed||start>end)throw new IOException("Bad block pointer");
            byte[] bytes;
            if(plain){if(len<wanted)throw new IOException("Short raw block");bytes=raw.read(base+start,wanted);}
            else if(len==0&&!cso)bytes=new byte[wanted];
            else bytes=inflate(raw.read(base+start,len),wanted,cso);
            cachedIndex=i;cached=bytes;return bytes;
        }
        public byte[] read(long pos,int len)throws IOException{
            bounds(length,pos,len);byte[] out=new byte[len];int n=0;
            while(n<len){int i=(int)(pos/block),off=(int)(pos%block);byte[] b=load(i);int take=Math.min(len-n,b.length-off);if(take<=0)throw new EOFException();System.arraycopy(b,off,out,n,take);n+=take;pos+=take;}return out;
        }
    }
    // Bounded format checks, independent of artwork extraction (which may legitimately fail).
    static boolean discHeader(Reader r,long offset)throws IOException{byte[] h=r.read(offset,32);return be32(h,0x1c)==0xc2339f3dL||be32(h,0x18)==0x5d1c9ea3L;}
    static boolean pspDisc(Reader r)throws IOException{
        for(int i=16;i<64;i++){byte[] b=r.read(i*2048L,2048);if(!ascii(b,1,5).equals("CD001"))return false;if((b[0]&255)==255)return false;if(b[0]==1){IsoEntry root=isoEntry(b,156);IsoEntry game=isoDirectory(r,root).get("PSP_GAME");return game!=null&&game.directory;}}return false;
    }
    static boolean elf(Reader raw,boolean mips)throws IOException{
        byte[] b=raw.read(0,20);
        if(b[0]!=0x7f||b[1]!='E'||b[2]!='L'||b[3]!='F'||b[4]!=1)return false;
        return mips?b[5]==1&&b[18]==8&&b[19]==0:b[5]==2&&b[18]==0&&b[19]==20;
    }
    static boolean compatible(Reader raw,int system,String filename){
        try{String ext=filename.substring(filename.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);byte[] h=raw.read(0,4);String magic=ascii(h,0,4);
            if(ext.equals("zip"))return h[0]=='P'&&h[1]=='K'&&((h[2]==3&&h[3]==4)||(h[2]==5&&h[3]==6)||(h[2]==7&&h[3]==8));
            if(ext.equals("rar")){byte[] b=raw.read(0,7);return magic.equals("Rar!")&&b[4]==0x1a&&b[5]==7&&(b[6]==0||(b[6]==1&&raw.read(7,1)[0]==0));}
            if(system<0&&(ext.equals("exe")||ext.equals("psexe")))return ascii(raw.read(0,8),0,8).equals("PS-X EXE");
            if(system<0&&ext.equals("iso")){
                // Shared extension: exclude positively identified PSP or GC/Wii discs from other profiles.
                try{if(discHeader(raw,0))return false;}catch(IOException ignored){}
                try{if(pspDisc(raw))return false;}catch(IOException ignored){}
                return true;
            }
            if(system==0){switch(ext){case "iso":return pspDisc(raw);case "cso":return magic.equals("CISO")&&pspDisc(new Blocks(raw,true));case "elf":return elf(raw,true);case "prx":return magic.equals("~PSP")||elf(raw,true);case "chd":return ascii(raw.read(0,8),0,8).equals("MComprHD");case "pbp":if(!magic.equals("\u0000PBP"))return false;byte[] pb=raw.read(0,40);long prev=40;for(int i=0;i<8;i++){long off=u32(pb,8+4*i);if(off<prev||off>raw.size())return false;prev=off;}return true;default:return false;}}
            if(system==1){switch(ext){case "iso":case "gcm":case "bin":return discHeader(raw,0);case "elf":return elf(raw,false);case "tgc":return be32(h,0)==0xae0f38a2L;case "nfs":case "m3u":case "m3u8":return raw.size()>0;case "gcz":return le32(h,0)==0xb10bc001&&discHeader(new Blocks(raw,false),0);case "rvz":return magic.equals("RVZ\u0001");case "wia":return magic.equals("WIA\u0001");case "wbfs":return magic.equals("WBFS");case "ciso":return magic.equals("CISO")&&discHeader(raw,0x8000);case "wad":return raw.size()>=0x20&&be32(h,0)==0x20;case "dol":byte[] d=raw.read(0,0x100);long entry=be32(d,0xe0);if(entry<0x80000000L||entry>=0x94000000L)return false;for(int i=0;i<7;i++){long off=be32(d,4*i),len=be32(d,0x90+4*i);if(len>0&&off>=0x100&&off<=raw.size()&&len<=raw.size()-off)return true;}return false;default:return false;}}
            return true;
        }catch(Exception e){return false;}
    }
    static Result extract(Reader raw,int system)throws IOException{
        byte[] h=raw.read(0,4);String magic=ascii(h,0,4);
        if(system==0){if(magic.equals("\u0000PBP"))return pbp(raw);if(magic.equals("CISO"))raw=new Blocks(raw,true);return psp(raw);}
        if(le32(h,0)==0xb10bc001)raw=new Blocks(raw,false);return gc(raw);
    }
    static byte[] entry(Reader r,long start,long length)throws IOException {if(length<=0||length>MAX_ART)return null;return r.read(start,(int)length);}
    static Result pbp(Reader r)throws IOException{
        byte[] h=r.read(0,40);long[] p=new long[8];for(int i=0;i<8;i++){p[i]=u32(h,8+4*i);if(p[i]<40||p[i]>r.size()||(i>0&&p[i]<p[i-1]))throw new IOException("Bad PBP");}
        Result a=new Result();a.icon=entry(r,p[1],p[2]-p[1]);a.banner=entry(r,p[4],p[5]-p[4]);a.audio=entry(r,p[5],p[6]-p[5]);return a;
    }
    static final class IsoEntry {long offset;int length;boolean directory;IsoEntry(long o,int l,boolean d){offset=o;length=l;directory=d;}}
    static IsoEntry isoEntry(byte[] b,int i)throws IOException{
        if(i+34>b.length||(b[i]&255)<34)throw new IOException("Bad ISO entry");return new IsoEntry(u32(b,i+2)*2048L,bounded(u32(b,i+10),Integer.MAX_VALUE),(b[i+25]&2)!=0);
    }
    static Map<String,IsoEntry> isoDirectory(Reader r,IsoEntry d)throws IOException{
        if(!d.directory)throw new IOException("Not a directory");byte[] b=r.read(d.offset,bounded(d.length,MAX_DIR));Map<String,IsoEntry> map=new HashMap<>();
        for(int i=0;i<b.length;){int n=b[i]&255;if(n==0){i=(i/2048+1)*2048;continue;}if(n<34||i+n>b.length)throw new IOException("Bad ISO record");int count=b[i+32]&255;if(count>n-33)throw new IOException("Bad ISO name");
            String name=ascii(b,i+33,count).split(";",2)[0].toUpperCase(Locale.ROOT);map.put(name,isoEntry(b,i));i+=n;}return map;
    }
    static byte[] findArt(Reader r,Map<String,IsoEntry> dir,String name)throws IOException {IsoEntry e=dir.get(name);return e==null||e.directory?null:entry(r,e.offset,e.length);}
    static Result psp(Reader r)throws IOException{
        byte[] p=null;for(int i=16;i<64;i++){byte[] b=r.read(i*2048L,2048);if(!ascii(b,1,5).equals("CD001"))throw new IOException("Not ISO9660");if(b[0]==1){p=b;break;}if((b[0]&255)==255)break;}
        if(p==null)throw new IOException("No ISO volume");IsoEntry root=isoEntry(p,156);IsoEntry game=isoDirectory(r,root).get("PSP_GAME");if(game==null)throw new IOException("No PSP_GAME");Map<String,IsoEntry> dir=isoDirectory(r,game);
        Result a=new Result();a.icon=findArt(r,dir,"ICON0.PNG");a.banner=findArt(r,dir,"PIC1.PNG");a.audio=findArt(r,dir,"SND0.AT3");return a;
    }
    static Result gc(Reader r)throws IOException{
        byte[] h=r.read(0,0x430);if(be32(h,0x1c)!=0xc2339f3dL)throw new IOException("Not a GameCube disc");Result a=new Result();a.id=ascii(h,0,6);
        long fst=be32(h,0x424);byte[] t=r.read(fst,bounded(be32(h,0x428),MAX_DIR));if(t.length<12||t[0]!=1)throw new IOException("Bad FST");int n=bounded(be32(t,8),t.length/12),names=n*12;
        for(int i=1;i<n;i++){int j=i*12;if(t[j]!=0)continue;int off=names+((t[j+1]&255)<<16)+((t[j+2]&255)<<8)+(t[j+3]&255);if(off<names||off>=t.length)continue;int end=off;while(end<t.length&&t[end]!=0&&end-off<512)end++;
            if(!ascii(t,off,end-off).equalsIgnoreCase("opening.bnr"))continue;
            long len=be32(t,j+8);if(len<0x1820)throw new IOException("Short banner");byte[] b=r.read(be32(t,j+4),0x1820);String magic=ascii(b,0,4);if(!magic.equals("BNR1")&&!magic.equals("BNR2"))throw new IOException("Bad banner");
            int[] pixels=new int[96*32];int pos=32;
            for(int by=0;by<32;by+=4)for(int bx=0;bx<96;bx+=4)for(int y=0;y<4;y++)for(int x=0;x<4;x++){
                int v=((b[pos++]&255)<<8)|(b[pos++]&255);int alpha,red,green,blue;
                if((v&0x8000)!=0){alpha=255;red=((v>>10)&31)*255/31;green=((v>>5)&31)*255/31;blue=(v&31)*255/31;}
                else{alpha=((v>>12)&7)*255/7;red=((v>>8)&15)*17;green=((v>>4)&15)*17;blue=(v&15)*17;}
                pixels[(by+y)*96+bx+x]=(alpha<<24)|(red<<16)|(green<<8)|blue;
            }a.gcPixels=pixels;break;
        }return a;
    }
}

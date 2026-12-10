package com.zimahub.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.*;
import org.json.*;
import android.database.Cursor;
import android.graphics.*;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.media.MediaPlayer;
import android.os.ParcelFileDescriptor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.view.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    static final int MAX_PLATFORMS=64;
    final String[] NAMES=new String[MAX_PLATFORMS], SHORT=new String[MAX_PLATFORMS], FOLDERS=new String[MAX_PLATFORMS], packages=new String[MAX_PLATFORMS], extensions=new String[MAX_PLATFORMS];
    int platformCount=0, layoutMode=1, pendingFolder=-1, pendingIcon=-1;
    final int[] platformIds=new int[MAX_PLATFORMS]; int nextPlatformId=2;
    int format(int sys){return EmulatorProfiles.format(packages[sys]);}
    int indexOfId(int id){for(int n=0;n<platformCount;n++)if(platformIds[n]==id)return n;return -1;}
    boolean hasPsp(){for(int n=0;n<platformCount;n++)if(format(n)==0&&packages[n].isEmpty())return true;return false;}
    static final int FOLDER_PICK=190, REGISTER_FOLDER=191, REGISTER_ICON=192, PLATFORM_ICON=202, BANNER=203, TITLE_ART=204, POSTER=205;
    boolean settingsOpen=false, choosingApp=false; int settingsTab=0; Registration registration;
    LinearLayout settingsBody, settingsRoot;
    SettingsNav settingsNav;
    ScrollView settingsScroll;
    FrameLayout settingsFrame, settingsPageHost;
    ImageView settingsBackdrop;
    TextView settingsSubheading;
    final SettingsTabView[] settingsTabs=new SettingsTabView[4];
    android.animation.ValueAnimator settingsAnimator;
    Runnable settingsBackAction;
    boolean settingsTabsVisible;
    int queuedSettingsTab=-1;
    String settingsPageTitle="";
    static final String[] SETTINGS_LABELS={"GERAL","INTERFACE","EMULADORES","JOGOS"};
    static final int SETTINGS_GEAR=0, SETTINGS_LAYOUT=1, SETTINGS_LAYERS=2, SETTINGS_GAMEPAD=3, SETTINGS_BACK=4, SETTINGS_CHEVRON=5;
    static final class Registration {boolean saving,iconLoading;String pkg="", name="", ext="", tree=""; Bitmap icon; EditText nameInput,extInput; TextView appText,folderText,iconText; int edit=-1;}
    
    static final String[] PSP_PACKAGES = {"org.ppsspp.ppsspp", "org.ppsspp.ppssppgold", "org.ppsspp.ppsspplegacy"};
    static final String DOLPHIN = "org.dolphinemu.dolphinemu";
    static final int WALLPAPER = 200, COVER = 201;
    final ArrayList<ArrayList<Game>> library = new ArrayList<>();
    final int[] selected = new int[MAX_PLATFORMS], generation = new int[MAX_PLATFORMS];
    final boolean[] loading = new boolean[MAX_PLATFORMS];
    final String[] status = new String[MAX_PLATFORMS];
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    final android.util.LruCache<String, Bitmap> coverCache = new android.util.LruCache<String,Bitmap>(8*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}};
    final Set<String> coverChecked = new HashSet<>(), manualMissing=new HashSet<>();
    final ExecutorService artWorker = Executors.newSingleThreadExecutor();
    final android.util.LruCache<String,Bitmap> autoCache=new android.util.LruCache<String,Bitmap>(8*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}};
    final Set<String> artPending=new HashSet<>(), artDone=new HashSet<>();
    final Bitmap[] logos=new Bitmap[MAX_PLATFORMS];
    final boolean[] customLogos=new boolean[MAX_PLATFORMS];
    final android.util.LruCache<String,Bitmap> panelCache=new android.util.LruCache<String,Bitmap>(20*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}};
    final Set<String> panelPending=new HashSet<>(),panelMissing=new HashSet<>();
    final Map<String,Integer> panelVersion=new HashMap<>();
    Game detailGame;
    Bitmap detailBanner;
    MediaPlayer preview;
    boolean previewEnabled;
    String previewStatus="";
    int detailToken=0, detailFocus=0;
    boolean previewPlaying=false, previewLoading=false, foreground=false;
    int audioToken=0;
    float detailFade=1;
    SharedPreferences prefs;
    HubView hub;
    SoundPool sounds;
    int[] soundIds = new int[5];
    int platform = 0;
    Game pendingCover;
    boolean soundEnabled;
    Bitmap wallpaper;
    float shade;
    float iconScale=1f;
    int navigationStream=0;
    long lastAxis = 0;

    static final class Game {
        final String name, filename;
        final long size, modified;
        final Uri uri;
        final int system, format;
        Game(String filename, Uri uri, int system,int format,long size,long modified) {
            this.filename=filename; this.uri=uri; this.system=system; this.format=format; this.name=title(filename);this.size=size;this.modified=modified;
        }
    }
    static String title(String s) {
        int dot = s.lastIndexOf('.'); if (dot > 0) s=s.substring(0,dot);
        s=s.replaceAll("(?i)\\s*\\(www\\.[^)]*\\)", "").replaceAll("(?i)\\s*\\((?:BR[^)]*|T[0-9][^)]*|BETA[^)]*|PT-BR[^)]*)\\)", "").replace('_',' ').trim();
        if (s.equalsIgnoreCase("Dante's")) return "Dante's Inferno";
        if (s.equalsIgnoreCase("Birth By Sleep")) return "Kingdom Hearts: Birth by Sleep";
        if (s.equalsIgnoreCase("Memórias Despedaçadas PSP")) return "Silent Hill: Shattered Memories";
        if (s.equalsIgnoreCase("Cafofo do Luizinho")) return "Luigi's Mansion";
        return s.isEmpty()?"Jogo sem nome":s;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("hub",MODE_PRIVATE);
        loadPlatforms();
        for(int i=0;i<MAX_PLATFORMS;i++){library.add(new ArrayList<>());status[i]="";}
        platform=Math.max(0,indexOfId(prefs.getInt("platform_id",prefs.getInt("platform",0))));
        layoutMode=Math.max(1,Math.min(3,prefs.getInt("layout_mode",1)));
        soundEnabled=prefs.getBoolean("sound",true);
        previewEnabled=prefs.getBoolean("preview_audio",false);
        loadLogos();
        iconScale=Math.max(1f,Math.min(1.15f,prefs.getFloat("icon_scale",1f)));
        shade=prefs.getFloat("shade",0f);
        if (Build.VERSION.SDK_INT>=28) {
            WindowManager.LayoutParams lp=getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setNavigationBarColor(Color.BLACK);
        if (Build.VERSION.SDK_INT>=29) getWindow().setNavigationBarContrastEnforced(false);
        wallpaper=BitmapFactory.decodeFile(new File(getFilesDir(),"wallpaper.jpg").getAbsolutePath());
        if(wallpaper==null) wallpaper=BitmapFactory.decodeResource(getResources(),R.drawable.wallpaper);
        initSound();
        hub=new HubView(); hub.platformPosition=platform;setContentView(hub); hub.requestFocus(); immersive();
        for(int i=0;i<platformCount;i++)scan(i);
    }
    void immersive(){
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null){ c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); c.hide(WindowInsets.Type.systemBars()); }
        } else getWindow().getDecorView().setSystemUiVisibility(5894|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)immersive();}
    @Override protected void onResume(){super.onResume();foreground=true;if(hub!=null){hub.fade=1;hub.invalidate();}immersive();}
    @Override protected void onPause(){queuedSettingsTab=-1;finishSettingsTransition();foreground=false;stopNavigationSound();stopPreview();if(hub!=null)hub.cancelAnimations();super.onPause();}
    @Override protected void onDestroy(){queuedSettingsTab=-1;finishSettingsTransition();worker.shutdownNow();artWorker.shutdownNow();stopPreview();if(hub!=null)hub.cancelAnimations();if(sounds!=null)sounds.release();super.onDestroy();}
    void initSound(){
        AudioAttributes a=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        sounds=new SoundPool.Builder().setAudioAttributes(a).setMaxStreams(3).build();
        int[] ids={R.raw.move,R.raw.switch_platform,R.raw.confirm,R.raw.back,R.raw.error};
        for(int i=0;i<ids.length;i++)soundIds[i]=sounds.load(this,ids[i],1);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
    }
    void stopNavigationSound(){if(sounds!=null&&navigationStream!=0){sounds.stop(navigationStream);navigationStream=0;}}
    void sound(int i){
        if(!soundEnabled||sounds==null)return;
        if(i==0||i==1){
            // Do not stack long navigation effects when the controller repeats a key.
            stopNavigationSound();
            float volume=i==0?.90f:.48f;
            navigationStream=sounds.play(soundIds[i],volume,volume,1,0,1f);
            if(navigationStream==0)android.util.Log.w("ZimaHubAudio","Navigation sound playback failed: "+i);
        }else sounds.play(soundIds[i],.72f,.72f,1,0,1f);
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    String key(int sys){return "tree_"+platformIds[sys];}
    void chooseFolder(int sys){
        if(sys<0||sys>=platformCount){showSettings(0);return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        Uri initial=DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:"+FOLDERS[sys]);
        pendingFolder=platformIds[sys];
        String old=prefs.getString(key(sys),null);
        if(old!=null){try{Uri tree=Uri.parse(old);initial=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));}catch(Exception ignored){}}
        i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,initial);
        try{startActivityForResult(i,FOLDER_PICK);}catch(Exception e){toast("Não foi possível abrir o seletor de pastas.");}
    }
    void chooseImage(int code){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivityForResult(i,code);}catch(Exception e){toast("Seletor de imagens indisponível.");}
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data); immersive();
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(req==REGISTER_FOLDER){if(registration!=null){try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){toast("Não foi possível manter a permissão. Escolha outra pasta.");return;}registration.tree=uri.toString();registration.folderText.setText(folderLabel(registration.tree));}return;}
        if(req==REGISTER_ICON){Registration r=registration;if(r!=null){r.iconLoading=true;worker.execute(()->{try{Bitmap b=readImage(uri,256);if(b==null)throw new IOException();runOnUiThread(()->{r.iconLoading=false;if(registration==r){r.icon=b;r.iconText.setText("Imagem escolhida ✓");}});}catch(Exception e){runOnUiThread(()->{r.iconLoading=false;toast("Imagem inválida");});}});}return;}
        if(req==PLATFORM_ICON){int stableId=pendingIcon;pendingIcon=-1;if(indexOfId(stableId)>=0){File dest=iconFileById(stableId);worker.execute(()->{try{Bitmap b=readImage(uri,256);if(b==null)throw new IOException();atomicImage(dest,b,true);runOnUiThread(()->{int sys=indexOfId(stableId);if(isDestroyed()||sys<0)return;logos[sys]=b;customLogos[sys]=true;hub.invalidate();toast("Ícone atualizado");});}catch(Exception e){runOnUiThread(()->toast("Não foi possível salvar o ícone"));}});}return;}
        if(req==BANNER||req==TITLE_ART||req==POSTER){Game g=pendingCover;pendingCover=null;if(g==null)return;String type=req==BANNER?"banner":req==TITLE_ART?"title":"poster";worker.execute(()->{try{Bitmap b=readImage(uri,req==BANNER?1920:req==TITLE_ART?1024:900);if(b==null)throw new IOException();atomicImage(customArtFile(g,type),b,true);runOnUiThread(()->{if(isDestroyed())return;String k=artKey(g,type);panelVersion.put(k,panelVersion.getOrDefault(k,0)+1);panelPending.remove(k);panelCache.put(k,b);panelMissing.remove(k);hub.invalidate();toast("Imagem atualizada");});}catch(Exception e){runOnUiThread(()->toast("Não foi possível importar a imagem"));}});return;}
        if(req==FOLDER_PICK){
            int sys=indexOfId(pendingFolder);pendingFolder=-1;if(sys<0)return;
            try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){toast("Acesso não permanente: poderá ser necessário selecionar a pasta novamente.");}
            final int stableId=platformIds[sys], kind=format(sys);final String ext=extensions[sys], tree=uri.toString();final int token=++generation[sys];
            toast("Verificando jogos da pasta…");
            worker.execute(()->{boolean ok=false;try{ok=firstRom(uri,DocumentsContract.getTreeDocumentId(uri),ext,kind,new HashSet<>(),0)!=null;}catch(Exception ignored){}final boolean found=ok;runOnUiThread(()->{int n=indexOfId(stableId);if(isDestroyed()||n<0||generation[n]!=token)return;if(!found){toast("Nenhum jogo compatível com "+SHORT[n]+" encontrado. A pasta anterior foi preservada.");scan(n);return;}prefs.edit().putString(key(n),tree).apply();library.get(n).clear();selected[n]=0;if(n==platform)hub.resetListPosition();scan(n);if(settingsOpen&&registration==null)showSettings(settingsTab);});});return;
        }
        if(req==WALLPAPER||req==COVER){
            Game g=pendingCover; pendingCover=null;
            if(req==COVER&&g==null)return;
            final File destination=req==WALLPAPER?new File(getFilesDir(),"wallpaper.jpg"):coverFile(g);
            worker.execute(()->{
                try{
                    Bitmap image=readImage(uri,req==WALLPAPER?2560:600);
                    if(image==null)throw new IOException("Imagem inválida");
                    File tmp=new File(destination.getAbsolutePath()+".tmp");
                    try(FileOutputStream out=new FileOutputStream(tmp)){if(!image.compress(Bitmap.CompressFormat.JPEG,94,out))throw new IOException("Falha ao salvar");}
                    if(!tmp.renameTo(destination)){tmp.delete();throw new IOException("Falha ao substituir");}
                    runOnUiThread(()->{
                        if(isDestroyed())return;
                        if(req==WALLPAPER){wallpaper=image;if(settingsBackdrop!=null)settingsBackdrop.setImageBitmap(wallpaper);}
                        else{coverCache.put(g.uri.toString(),image);coverChecked.remove(g.uri.toString());manualMissing.remove(g.uri.toString());}
                        hub.invalidate();sound(2);
                    });
                }catch(Exception e){runOnUiThread(()->toast("Não foi possível importar esta imagem."));}
            });
        }
    }
    Bitmap readImage(Uri uri,int max) throws IOException{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<1||o.outHeight<1)return null;
        int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>max*1.5)sample*=2;
        o.inJustDecodeBounds=false;o.inSampleSize=sample;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            Bitmap b=BitmapFactory.decodeStream(in,null,o);
            if(b==null)return null;
            int longest=Math.max(b.getWidth(),b.getHeight());
            if(longest>max){float f=max/(float)longest;Bitmap resized=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*f)),Math.max(1,Math.round(b.getHeight()*f)),true);if(resized!=b)b.recycle();return resized;}
            return b;
        }
    }
    File coverFile(Game g){
        String k=g.uri.toString();
        try{byte[] b=MessageDigest.getInstance("SHA-256").digest(k.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));k=s.toString();}catch(Exception e){k=Integer.toHexString(k.hashCode());}
        File dir=new File(getFilesDir(),"covers");dir.mkdirs();return new File(dir,k+".jpg");
    }
    void addPlatformRecord(int id,String name,String label,String pkg,String ext,String folder){
        int n=platformCount++;platformIds[n]=id;NAMES[n]=name;SHORT[n]=label;packages[n]=pkg;extensions[n]=EmulatorProfiles.currentExtensions(pkg,ext);FOLDERS[n]=folder;
    }
    void loadPlatforms(){
        String stored=prefs.getString("platforms_modular",null);
        if(stored==null){
            addPlatformRecord(0,"PlayStation Portable","PSP","",EmulatorProfiles.PSP_EXT,"Download/9. PPSSPP/PSP/GAME");
            addPlatformRecord(1,"Nintendo GameCube / Wii","Dolphin",DOLPHIN,EmulatorProfiles.DOLPHIN_EXT,"Download/10. Dolphin");
            try{JSONArray a=new JSONArray(prefs.getString("platforms_v3","[]"));for(int i=0;i<a.length()&&platformCount<MAX_PLATFORMS;i++){JSONObject j=a.getJSONObject(i);String name=j.getString("name"),pkg=j.getString("package"),ext=EmulatorProfiles.currentExtensions(pkg,j.getString("ext"));if(name.trim().isEmpty()||pkg.isEmpty()||ext.isEmpty())continue;String restricted=EmulatorProfiles.restrictExtensions(pkg,ext);if(restricted.isEmpty()&&EmulatorProfiles.forPackage(pkg)!=null)restricted=EmulatorProfiles.forPackage(pkg).extensions;addPlatformRecord(i+2,name,name,pkg,restricted,"Download");nextPlatformId=Math.max(nextPlatformId,i+3);}}catch(JSONException ignored){}
            savePlatforms();return;
        }
        nextPlatformId=Math.max(2,prefs.getInt("platform_next_id",2));
        try{JSONArray a=new JSONArray(stored);for(int i=0;i<a.length()&&platformCount<MAX_PLATFORMS;i++){JSONObject j=a.getJSONObject(i);int id=j.getInt("id");if(id<0||indexOfId(id)>=0)continue;String pkg=j.getString("package"),ext=EmulatorProfiles.currentExtensions(pkg,j.getString("ext"));if(ext.isEmpty())continue;addPlatformRecord(id,j.getString("name"),j.getString("label"),pkg,ext,j.optString("folder","Download"));nextPlatformId=Math.max(nextPlatformId,id+1);}}catch(JSONException ignored){}
    }
    void savePlatforms(){JSONArray a=new JSONArray();for(int n=0;n<platformCount;n++){JSONObject j=new JSONObject();try{j.put("id",platformIds[n]);j.put("name",NAMES[n]);j.put("label",SHORT[n]);j.put("package",packages[n]);j.put("ext",extensions[n]);j.put("folder",FOLDERS[n]);a.put(j);}catch(JSONException ignored){}}prefs.edit().putString("platforms_modular",a.toString()).putInt("platform_next_id",nextPlatformId).apply();}
    File iconFileById(int id){return new File(getFilesDir(),"platform_"+id+".png");}
    File platformIconFile(int sys){return iconFileById(platformIds[sys]);}
    Bitmap defaultLogo(int n){BitmapFactory.Options opts=new BitmapFactory.Options();opts.inScaled=false;int f=format(n);return f>=0?BitmapFactory.decodeResource(getResources(),f==0?R.drawable.icon_psp:R.drawable.icon_dolphin,opts):applicationIcon(packages[n]);}
    void confirmRemovePlatform(int sys){
        final int id=platformIds[sys];String name=SHORT[sys];screen("EXCLUIR EMULADOR",()->showSettings(0),false);
        heading(name);info("Remove o cadastro e sua pasta da biblioteca do Zima. Não desinstala o emulador, não apaga ROMs, saves nem as artes dos jogos.");
        row("Excluir cadastro", "Esta ação pode ser revertida cadastrando o emulador novamente.",()->{int n=indexOfId(id);if(n>=0)removePlatform(n);});row("Cancelar",null,()->showSettings(0));
    }
    void removePlatform(int sys){
        hub.cancelAnimations();int currentId=platformCount>0?platformIds[platform]:-1;
        for(int n=0;n<MAX_PLATFORMS;n++){generation[n]++;library.get(n).clear();selected[n]=0;loading[n]=false;status[n]="";}
        prefs.edit().remove(key(sys)).apply();
        for(int n=sys;n<platformCount-1;n++){int k=n+1;platformIds[n]=platformIds[k];NAMES[n]=NAMES[k];SHORT[n]=SHORT[k];packages[n]=packages[k];extensions[n]=extensions[k];FOLDERS[n]=FOLDERS[k];logos[n]=logos[k];customLogos[n]=customLogos[k];}
        platformCount--;logos[platformCount]=null;customLogos[platformCount]=false;pendingFolder=-1;pendingIcon=-1;
        int next=indexOfId(currentId);platform=next>=0?next:Math.max(0,Math.min(sys,platformCount-1));prefs.edit().putInt("platform_id",platformCount==0?-1:platformIds[platform]).apply();savePlatforms();
        hub.platformPosition=platform;hub.platformFrom=platform;hub.resetListPosition();for(int n=0;n<platformCount;n++)scan(n);showSettings(0);toast("Emulador excluído da biblioteca");
    }
    void atomicImage(File dest,Bitmap b,boolean png)throws IOException{File tmp=new File(dest.getPath()+".tmp");try(FileOutputStream out=new FileOutputStream(tmp)){if(!b.compress(png?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,94,out))throw new IOException();}if(!tmp.renameTo(dest)){tmp.delete();throw new IOException();}}
    void loadLogos(){for(int n=0;n<platformCount;n++){Bitmap b=BitmapFactory.decodeFile(platformIconFile(n).getPath());logos[n]=b!=null?b:defaultLogo(n);customLogos[n]=b!=null;}}
    Bitmap applicationIcon(String pkg){try{android.graphics.drawable.Drawable d=getPackageManager().getApplicationIcon(pkg);Bitmap b=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);d.setBounds(0,0,128,128);d.draw(c);return b;}catch(Exception e){return null;}}
    File artDir(Game g){File d=new File(getCacheDir(),"romart_v2/"+coverFile(g).getName().replace(".jpg","")+"_"+g.size+"_"+g.modified);d.mkdirs();return d;}
    File artFile(Game g,String name){return new File(artDir(g),name);}
    void writeBytes(File file,byte[] b)throws IOException{if(b==null||b.length==0)return;try(FileOutputStream o=new FileOutputStream(file)){o.write(b);}}
    Bitmap decodeArt(byte[] data){
        if(data==null)return null;BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);
        if(o.outWidth<1||o.outHeight<1||o.outWidth>8192||o.outHeight>8192)return null;
        o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1280)o.inSampleSize*=2;o.inJustDecodeBounds=false;return BitmapFactory.decodeByteArray(data,0,data.length,o);
    }
    void saveBitmap(File f,Bitmap b)throws IOException{if(b==null)return;try(FileOutputStream o=new FileOutputStream(f)){if(!b.compress(Bitmap.CompressFormat.PNG,100,o))throw new IOException("PNG");}}
    void extract(Game g){
        int format=g.format;if(format<0||EmulatorProfiles.archive(g.filename))return;
        File marker=artFile(g,"done");if(marker.exists())return;
        try {
            ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(g.uri,"r");
            if(fd==null)throw new IOException("ROM");
            try(FileInputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){
                RomArt.Result a=RomArt.extract(new RomArt.Raw(in.getChannel()),format);
                Bitmap icon=decodeArt(a.icon),banner=decodeArt(a.banner);
                if(a.gcPixels!=null){banner=Bitmap.createBitmap(a.gcPixels,96,32,Bitmap.Config.ARGB_8888);icon=banner;}
                if(icon!=null)saveBitmap(artFile(g,"icon.png"),icon);
                if(banner!=null)saveBitmap(artFile(g,"banner.png"),banner);
                writeBytes(artFile(g,"preview.at3"),a.audio);
            }
        }catch(Exception ignored){}
        try{marker.createNewFile();}catch(Exception ignored){}
    }
    Bitmap getCover(Game g){
        String k=g.uri.toString();Bitmap b=coverCache.get(k);if(b!=null)return b;
        if(!coverChecked.contains(k)&&!manualMissing.contains(k)){
            coverChecked.add(k);File f=coverFile(g);
            artWorker.execute(()->{Bitmap img=BitmapFactory.decodeFile(f.getAbsolutePath());runOnUiThread(()->{coverChecked.remove(k);if(isDestroyed())return;if(img!=null)coverCache.put(k,img);else manualMissing.add(k);hub.invalidate();});});
        }
        b=autoCache.get(k);if(b!=null)return b;
        if(artPending.contains(k)||artDone.contains(k))return null;
        artPending.add(k);
        artWorker.execute(()->{
            extract(g);Bitmap img=BitmapFactory.decodeFile(artFile(g,"icon.png").getAbsolutePath());
            if(img==null)img=BitmapFactory.decodeFile(artFile(g,"banner.png").getAbsolutePath());
            final Bitmap found=img;runOnUiThread(()->{artPending.remove(k);if(isDestroyed())return;if(found!=null)autoCache.put(k,found);else artDone.add(k);hub.invalidate();});
        });return null;
    }
    void stopPreview(){audioToken++;previewLoading=false;MediaPlayer p=preview;preview=null;previewPlaying=false;if(p!=null){try{p.release();}catch(Exception ignored){}}}
    File decodedPreview(Game g){
        File raw=artFile(g,"preview.at3"),out=artFile(g,"preview_pcm.wav");
        if(out.isFile()&&out.length()>44)return out;
        if(!raw.isFile())return null;
        // Gradle builds include FFmpegKit; the dependency-free local build falls back to platform audio.
        try{
            Class<?> kit=Class.forName("com.arthenica.ffmpegkit.FFmpegKit");
            String[] args={"-nostdin","-v","error","-protocol_whitelist","file,pipe","-y","-i",raw.getAbsolutePath(),"-t","45","-vn","-ac","2","-ar","44100","-c:a","pcm_s16le",out.getAbsolutePath()};
            Object session=kit.getMethod("executeWithArguments",String[].class).invoke(null,(Object)args);
            Object rc=session.getClass().getMethod("getReturnCode").invoke(session);
            if(rc!=null&&((Number)rc.getClass().getMethod("getValue").invoke(rc)).intValue()==0&&out.length()>44)return out;
        }catch(Exception|LinkageError ignored){}
        out.delete();return raw;
    }
    void playPreview(){
        if(detailGame==null)return;stopPreview();Game game=detailGame;int token=audioToken;previewLoading=true;previewStatus="Preparando áudio…";hub.invalidate();
        artWorker.execute(()->{extract(game);File f=decodedPreview(game);runOnUiThread(()->{
            if(isDestroyed()||detailGame!=game||audioToken!=token||!foreground)return;
            if(f==null){previewLoading=false;previewStatus="Sem áudio de apresentação nesta ROM";hub.invalidate();return;}
            try{
                MediaPlayer p=new MediaPlayer();preview=p;p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                p.setDataSource(f.getAbsolutePath());p.setLooping(true);p.setVolume(.5f,.5f);
                p.setOnPreparedListener(mp->{if(preview!=mp||detailGame!=game||!foreground)return;mp.start();previewLoading=false;previewPlaying=true;previewStatus="Áudio de apresentação • tocando";hub.invalidate();});
                p.setOnErrorListener((mp,what,extra)->{if(preview==mp){stopPreview();previewStatus="Não foi possível decodificar este áudio";hub.invalidate();}return true;});
                p.prepareAsync();
            }catch(Exception e){stopPreview();previewStatus="Não foi possível decodificar este áudio";}hub.invalidate();
        });});
    }
    void openDetails(){
        hub.resetListPosition();
        Game g=gameAt(platform);if(g==null)return;
        stopPreview();detailGame=g;detailBanner=null;detailFocus=0;previewStatus="Lendo informações da ROM…";int token=++detailToken;sound(2);hub.animateDetails();
        artWorker.execute(()->{extract(g);Bitmap b=BitmapFactory.decodeFile(artFile(g,"banner.png").getAbsolutePath());boolean audio=artFile(g,"preview.at3").isFile();
            runOnUiThread(()->{if(isDestroyed()||detailToken!=token||detailGame!=g)return;detailBanner=b;previewStatus=audio?"Áudio de apresentação disponível":"Sem áudio de apresentação";hub.invalidate();if(previewEnabled&&audio&&foreground)playPreview();});});
    }
    void closeDetails(){stopPreview();detailGame=null;detailBanner=null;detailToken++;sound(3);hub.invalidate();}
    void detailAction(int i){if(detailGame==null)return;detailFocus=i;
        if(i==0){closeDetails();launch();}
        else if(i==1){if(preview!=null||previewLoading){stopPreview();previewStatus="Áudio pausado";hub.invalidate();}else playPreview();}
        else if(i==2)gameOptions();else closeDetails();
    }
    boolean valid(String name,int sys){return EmulatorProfiles.matches(name,extensions[sys]);}
    final Map<Integer,ArrayList<String>> ignoredRomReports=new HashMap<>();
    void scan(int sys){
        String treeString=prefs.getString(key(sys),null);
        int token=++generation[sys];final int stableId=platformIds[sys],kind=format(sys);final String ext=extensions[sys];
        if(treeString==null){ignoredRomReports.remove(stableId);loading[sys]=false;status[sys]="Selecione a pasta dos jogos";hub.invalidate();return;}
        loading[sys]=true;status[sys]="Lendo a biblioteca…";hub.invalidate();
        worker.execute(()->{
            ArrayList<Game> result=new ArrayList<>();ArrayList<String> ignored=new ArrayList<>();String message="";
            try{
                Uri tree=Uri.parse(treeString);String root=DocumentsContract.getTreeDocumentId(tree);
                walk(tree,root,sys,kind,ext,result,ignored,new HashSet<>(),0);
                Collator order=Collator.getInstance(new Locale("pt","BR"));order.setStrength(Collator.PRIMARY);
                Collections.sort(result,(a,b)->order.compare(a.name,b.name));
                if(result.isEmpty())message="Nenhuma ROM compatível encontrada nesta pasta";
            }catch(Exception e){message="Acesso à pasta indisponível. Selecione novamente.";}
            String msg=message;
            runOnUiThread(()->{
                if(isDestroyed()||indexOfId(stableId)!=sys||generation[sys]!=token)return;
                String previous=gameAt(sys)==null?"":gameAt(sys).uri.toString();
                ignoredRomReports.put(stableId,ignored);library.set(sys,result);loading[sys]=false;status[sys]=msg;selected[sys]=0;
                for(int j=0;j<result.size();j++)if(previous.equals(result.get(j).uri.toString())){selected[sys]=j;break;}
                if(sys==platform)hub.resetListPosition();else hub.invalidate();
            });
        });
    }
    void walk(Uri tree,String id,int sys,int kind,String ext,List<Game> out,List<String> ignored,Set<String> seen,int depth) throws Exception{
        if(depth>12||out.size()>=10000||!seen.add(id))return;
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
        String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        ArrayList<String> dirs=new ArrayList<>();
        try(Cursor c=getContentResolver().query(children,cols,null,null,null)){
            if(c==null)throw new IOException("Pasta inacessível");
            while(c.moveToNext()&&out.size()<10000){
                String child=c.getString(0),name=c.getString(1),mime=c.getString(2);
                if(child==null||name==null)continue;
                if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){
                    String n=name.toLowerCase(Locale.ROOT);
                    if(!Arrays.asList("savedata","ppsspp_state","system","cheats","textures","shaders","themes","plugins","cache","config","screenshots","states","saves").contains(n)&&!n.startsWith("."))dirs.add(child);
                }else if(EmulatorProfiles.matches(name,ext)&&(!name.equalsIgnoreCase("EBOOT.PBP")||!id.toLowerCase(Locale.ROOT).contains("update"))){
                    Uri u=DocumentsContract.buildDocumentUriUsingTree(tree,child);if(compatibleRom(u,name,kind))out.add(new Game(name,u,sys,kind,c.getLong(3),c.getLong(4)));else if(ignored.size()<1000)ignored.add(name);
                }
            }
        }
        for(String d:dirs)walk(tree,d,sys,kind,ext,out,ignored,seen,depth+1);
    }
    Game gameAt(int sys){if(sys<0||sys>=platformCount)return null;ArrayList<Game> l=library.get(sys);return selected[sys]>=0&&selected[sys]<l.size()?l.get(selected[sys]):null;}
    boolean installed(String pkg){if(pkg==null||pkg.isEmpty())return false;try{getPackageManager().getPackageInfo(pkg,0);return true;}catch(PackageManager.NameNotFoundException e){return false;}}
    String pspPackage(){String chosen=prefs.getString("psp_package","");if(EmulatorProfiles.isPsp(chosen)&&installed(chosen))return chosen;for(String p:PSP_PACKAGES)if(installed(p))return p;return null;}
    void launch(){
        if(platformCount==0){showSettings(0);return;}
        hub.resetListPosition();
        Game g=gameAt(platform);
        if(g==null){if(!loading[platform])chooseFolder(platform);return;}
        String pkg=format(g.system)==0&&packages[g.system].isEmpty()?pspPackage():packages[g.system];
        if(pkg==null||!installed(pkg)){sound(4);toast(format(g.system)==0?"Instale o PPSSPP ou PPSSPP Gold primeiro.":"Instale o emulador cadastrado primeiro.");return;}
        Intent i;
        if(format(g.system)==0){
            i=new Intent(Intent.ACTION_VIEW);i.setClassName(pkg,"org.ppsspp.ppsspp.PpssppActivity");
            i.setDataAndType(g.uri,"application/octet-stream");i.addCategory(Intent.CATEGORY_DEFAULT);
            i.putExtra("org.ppsspp.ppsspp.Args","--pause-menu-exit");
        }else if(format(g.system)==1){
            i=new Intent(Intent.ACTION_MAIN);i.setClassName(pkg,"org.dolphinemu.dolphinemu.ui.main.MainActivity");
            i.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);i.putExtra("AutoStartFile",g.uri.toString());
        }else{
            i=customLaunch(pkg,g.uri);
            if(i==null){sound(4);toast("Este aplicativo não anuncia abertura de ROMs externas. Escolha um emulador compatível em Configurações.");return;}
        }
        i.setClipData(ClipData.newRawUri("ROM",g.uri));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try{
            // Dolphin receives the URI as a string extra; an explicit grant also covers this case.
            if(format(g.system)!=0){try{grantUriPermission(pkg,g.uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}}
            if(EmulatorProfiles.archive(g.filename))toast("Arquivo compactado: se o emulador não abrir, extraia os jogos e atualize a biblioteca.");
            sound(2); startActivity(i);
        }catch(Exception e){sound(4);toast("Não foi possível abrir esta ROM. Confirme o emulador e selecione a pasta novamente.");}
    }
    void selectPlatform(int p){
        if(platformCount==0)return;
        p=Math.max(0,Math.min(platformCount-1,p));if(p==platform)return;
        platform=p;prefs.edit().putInt("platform_id",platformIds[p]).apply();sound(1);hub.animatePlatform();
    }
    void move(int delta){
        if(platformCount==0)return;
        int n=library.get(platform).size();if(n==0)return;
        int old=selected[platform],next=Math.max(0,Math.min(n-1,old+delta));if(old==next)return;
        selected[platform]=next;sound(0);hub.animateList();
    }
    void options(){if(detailGame!=null)closeDetails();sound(2);showSettings(settingsTab);}
    void iconSizeDialog(){float[] values={1f,1.08f,1.15f};String[] labels={"Padrão (100%)","Um pouco maior (108%)","Maior (115%)"};screen("TAMANHO DOS ÍCONES",()->showSettings(1),false);for(int j=0;j<values.length;j++){int i=j;row((Math.abs(iconScale-values[i])<.01f?"●  ":"○  ")+labels[i],null,()->{iconScale=values[i];prefs.edit().putFloat("icon_scale",iconScale).apply();hub.invalidate();showSettings(1);});}}
    void shadeDialog(){float[] values={0f,.15f,.30f,.45f,.60f};String[] labels={"Original","15%","30%","45%","60%"};screen("CONTRASTE DO FUNDO",()->showSettings(1),false);for(int j=0;j<values.length;j++){int i=j;row((Math.abs(shade-values[i])<.01f?"●  ":"○  ")+labels[i],null,()->{shade=values[i];prefs.edit().putFloat("shade",shade).apply();hub.invalidate();showSettings(1);});}}
    void pspDialog(){String[] pkgs={"",PSP_PACKAGES[0],PSP_PACKAGES[1],PSP_PACKAGES[2]},names={"Automático","PPSSPP","PPSSPP Gold","PPSSPP Legacy"};screen("EDIÇÃO DO PPSSPP",()->showSettings(0),false);for(int j=0;j<pkgs.length;j++){int i=j;row((prefs.getString("psp_package","").equals(pkgs[i])?"●  ":"○  ")+names[i],i==0?"Seleciona automaticamente uma edição instalada":installed(pkgs[i])?"Instalado":"Não instalado",()->{prefs.edit().putString("psp_package",pkgs[i]).apply();showSettings(0);});}}
    void gameOptions(){Game g=gameAt(platform);if(g==null){toast("Nenhum jogo selecionado.");return;}if(detailGame!=null)closeDetails();showSettings(3);}
    @Override public boolean onKeyDown(int key,KeyEvent event){
        if(settingsOpen){
            if(key==KeyEvent.KEYCODE_BUTTON_B||key==KeyEvent.KEYCODE_BACK){if(event.getRepeatCount()==0)onBackPressed();return true;}
            if(settingsTabsVisible&&(key==KeyEvent.KEYCODE_BUTTON_L1||key==KeyEvent.KEYCODE_BUTTON_R1)){if(event.getRepeatCount()==0){int target=queuedSettingsTab>=0?queuedSettingsTab:settingsTab;requestSettingsTab(Math.max(0,Math.min(3,target+(key==KeyEvent.KEYCODE_BUTTON_R1?1:-1))));}return true;}
            if(key==KeyEvent.KEYCODE_BUTTON_A){View v=getCurrentFocus();if(v!=null&&v.isClickable()&&!(v instanceof EditText)){if(event.getRepeatCount()==0&&(settingsAnimator==null||v instanceof SettingsTabView))v.performClick();return true;}}
            return super.onKeyDown(key,event);
        }

        if(detailGame!=null){switch(key){
            case KeyEvent.KEYCODE_DPAD_UP:case KeyEvent.KEYCODE_DPAD_LEFT:detailFocus=(detailFocus+3)%4;sound(0);hub.invalidate();return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:case KeyEvent.KEYCODE_DPAD_RIGHT:detailFocus=(detailFocus+1)%4;sound(0);hub.invalidate();return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_BUTTON_A:if(event.getRepeatCount()==0)detailAction(detailFocus);return true;
            case KeyEvent.KEYCODE_BUTTON_B:case KeyEvent.KEYCODE_BACK:case KeyEvent.KEYCODE_BUTTON_X:closeDetails();return true;
        }}
        switch(key){
            case KeyEvent.KEYCODE_DPAD_LEFT:if(layoutMode==2)move(-1);else selectPlatform(platform-1);return true;
            case KeyEvent.KEYCODE_BUTTON_L1:selectPlatform(platform-1);return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:if(layoutMode==2)move(1);else selectPlatform(platform+1);return true;
            case KeyEvent.KEYCODE_BUTTON_R1:selectPlatform(platform+1);return true;
            case KeyEvent.KEYCODE_DPAD_UP:if(layoutMode==2)selectPlatform(platform-1);else move(-1);return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:if(layoutMode==2)selectPlatform(platform+1);else move(1);return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_BUTTON_A:if(event.getRepeatCount()==0)launch();return true;
            case KeyEvent.KEYCODE_BUTTON_X:if(event.getRepeatCount()==0)openDetails();return true;
            case KeyEvent.KEYCODE_BUTTON_START:case KeyEvent.KEYCODE_MENU:if(event.getRepeatCount()==0)options();return true;
            case KeyEvent.KEYCODE_BUTTON_B:if(event.getRepeatCount()==0){sound(3);options();}return true;
            default:return super.onKeyDown(key,event);
        }
    }
    @Override public boolean onGenericMotionEvent(MotionEvent event){
        if(settingsOpen){if((event.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK&&event.getAction()==MotionEvent.ACTION_MOVE){float x=event.getAxisValue(MotionEvent.AXIS_HAT_X),y=event.getAxisValue(MotionEvent.AXIS_HAT_Y);if(Math.abs(x)<.5f)x=event.getAxisValue(MotionEvent.AXIS_X);if(Math.abs(y)<.5f)y=event.getAxisValue(MotionEvent.AXIS_Y);long now=android.os.SystemClock.uptimeMillis();if(Math.max(Math.abs(x),Math.abs(y))<.35f){lastAxis=0;return true;}if(now-lastAxis>190&&Math.max(Math.abs(x),Math.abs(y))>.55f){lastAxis=now;View v=getCurrentFocus();if(v!=null){View next=v.focusSearch(Math.abs(x)>Math.abs(y)?(x>0?View.FOCUS_RIGHT:View.FOCUS_LEFT):(y>0?View.FOCUS_DOWN:View.FOCUS_UP));if(next!=null)next.requestFocus();}}return true;}return super.onGenericMotionEvent(event);}
        if((event.getSource()&android.view.InputDevice.SOURCE_JOYSTICK)==android.view.InputDevice.SOURCE_JOYSTICK&&event.getAction()==MotionEvent.ACTION_MOVE){
            float x=event.getAxisValue(MotionEvent.AXIS_HAT_X),y=event.getAxisValue(MotionEvent.AXIS_HAT_Y);
            if(Math.abs(x)<.5f)x=event.getAxisValue(MotionEvent.AXIS_X);if(Math.abs(y)<.5f)y=event.getAxisValue(MotionEvent.AXIS_Y);
            long now=android.os.SystemClock.uptimeMillis();
            if(Math.max(Math.abs(x),Math.abs(y))<.35f){lastAxis=0;return true;}
            if(now-lastAxis>=190){lastAxis=now;if(detailGame!=null){detailFocus=(detailFocus+((Math.abs(x)>Math.abs(y)?x:y)>0?1:3))%4;sound(0);hub.invalidate();return true;}if(Math.abs(x)>Math.abs(y)&&Math.abs(x)>.55f){if(layoutMode==2)move(x>0?1:-1);else selectPlatform(platform+(x>0?1:-1));}else if(Math.abs(y)>.55f){if(layoutMode==2)selectPlatform(platform+(y>0?1:-1));else move(y>0?1:-1);}}return true;
        }return super.onGenericMotionEvent(event);
    }
    @Override public void onBackPressed(){if(settingsOpen){navigateSettingsBack();return;}if(detailGame!=null){closeDetails();return;}sound(3);options();}

    Intent customLaunch(String pkg,Uri uri){
        EmulatorProfiles.Spec spec=EmulatorProfiles.forPackage(pkg);
        if(spec!=null){
            Intent i=new Intent(spec.action).setClassName(pkg,spec.activity);
            if(spec.data){if(pkg.startsWith("org.ppsspp.ppsspp"))i.setDataAndType(uri,"application/octet-stream");else i.setData(uri);}
            if(!spec.extra.isEmpty())i.putExtra(spec.extra,uri.toString());
            if(pkg.startsWith("org.ppsspp.ppsspp"))i.putExtra("org.ppsspp.ppsspp.Args","--pause-menu-exit");
            if(pkg.equals(DOLPHIN))i.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
            if(pkg.equals("com.github.stenzek.duckstation"))i.putExtra("resumeState",false);
            if(canLaunch(i))return i;
        }
        if(EmulatorProfiles.complex(pkg))return null;
        for(String type:new String[]{null,"application/octet-stream","*/*"}){
            Intent i=new Intent(Intent.ACTION_VIEW).setPackage(pkg);
            if(type==null)i.setData(uri);else i.setDataAndType(uri,type);
            if(canLaunch(i))return i;
        }
        return null;
    }
    boolean canLaunch(Intent i){ResolveInfo r=getPackageManager().resolveActivity(i,PackageManager.MATCH_DEFAULT_ONLY);return r!=null&&r.activityInfo!=null&&r.activityInfo.exported&&r.activityInfo.enabled&&r.activityInfo.applicationInfo.enabled;}
    File customArtFile(Game g,String type){File d=new File(getFilesDir(),"art_"+type);d.mkdirs();return new File(d,coverFile(g).getName().replace(".jpg",".png"));}
    String artKey(Game g,String type){return g.uri.toString()+"|"+type;}
    Bitmap getPanelArt(Game g,String type){
        if(g==null)return null;
        String k=artKey(g,type);Bitmap b=panelCache.get(k);if(b!=null)return b;
        if(!panelPending.contains(k)&&!panelMissing.contains(k)){
            panelPending.add(k);int version=panelVersion.getOrDefault(k,0);artWorker.execute(()->{
                Bitmap im=BitmapFactory.decodeFile(customArtFile(g,type).getPath());
                if(im==null&&type.equals("banner")){extract(g);im=BitmapFactory.decodeFile(artFile(g,"banner.png").getPath());}
                final Bitmap found=im;runOnUiThread(()->{if(isDestroyed()||panelVersion.getOrDefault(k,0)!=version)return;panelPending.remove(k);if(found!=null){if(panelCache.get(k)==null)panelCache.put(k,found);}else if(panelCache.get(k)==null)panelMissing.add(k);hub.invalidate();});
            });
        }
        if(type.equals("poster"))return getCover(g);
        return null;
    }
    void resetArt(Game g,String type){String k=artKey(g,type);worker.execute(()->{File f=customArtFile(g,type);boolean ok=!f.exists()||f.delete();runOnUiThread(()->{if(isDestroyed())return;if(!ok){toast("Não foi possível restaurar a imagem");return;}panelVersion.put(k,panelVersion.getOrDefault(k,0)+1);panelPending.remove(k);panelCache.remove(k);panelMissing.remove(k);hub.invalidate();toast("Imagem original restaurada");});});}
    void pickArt(Game g,int code){pendingCover=g;chooseImage(code);}
    String folderLabel(String tree){if(tree==null||tree.isEmpty())return "Nenhuma pasta selecionada";try{return DocumentsContract.getTreeDocumentId(Uri.parse(tree)).replace("primary:","Armazenamento / ");}catch(Exception e){return tree;}}
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    final int UI_BG=0xff090e12,UI_PANEL=0xff141b20,UI_TEXT=0xffeef7fa,UI_MUTED=0xffa4b8c0,UI_ICE=0xff78d9f1;
    GradientDrawable bg(int color,int border){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(3));if(border!=0)d.setStroke(dp(1),border);return d;}
    StateListDrawable focusBg(){StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},bg(0xff1c3844,UI_ICE));d.addState(new int[]{android.R.attr.state_pressed},bg(0xff234552,UI_ICE));d.addState(new int[]{},bg(UI_PANEL,0xff29353c));return d;}
    TextView text(String title,int sp,int color){TextView v=new TextView(this);v.setText(title);v.setTextSize(sp);v.setTextColor(color);v.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));return v;}
    TextView control(String title,Runnable onClick){TextView v=text(title,16,UI_TEXT);v.setGravity(Gravity.CENTER_VERTICAL);v.setPadding(dp(14),dp(8),dp(14),dp(8));v.setMinHeight(dp(44));v.setBackground(focusBg());v.setFocusable(true);v.setClickable(true);v.setOnClickListener(x->{sound(0);onClick.run();});return v;}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    void add(LinearLayout l,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(6);l.addView(v,p);}
    void info(String title){TextView v=text(title,13,UI_MUTED);v.setPadding(dp(4),dp(4),dp(4),dp(7));add(settingsBody,v);}
    void heading(String title){TextView v=text(title,13,UI_ICE);v.setLetterSpacing(.13f);v.setPadding(dp(4),dp(12),0,dp(4));add(settingsBody,v);}
    GradientDrawable settingsShape(int color,int border,float radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(Math.max(1,dp(.7f)),border);return d;
    }
    StateListDrawable settingsRowBackground(){
        StateListDrawable d=new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused},settingsShape(0xff16282f,UI_ICE,9));
        d.addState(new int[]{android.R.attr.state_pressed},settingsShape(0xff1b3038,UI_ICE,9));
        d.addState(new int[]{},settingsShape(0xff101214,0xff535c60,9));return d;
    }
    void row(String title,String subtitle,Runnable action){
        LinearLayout row=vertical();row.setPadding(dp(13),dp(8),dp(13),dp(8));row.setMinimumHeight(dp(38));row.setBackground(settingsRowBackground());row.setFocusable(true);row.setClickable(true);
        LinearLayout top=new LinearLayout(this);top.setOrientation(LinearLayout.HORIZONTAL);top.setGravity(Gravity.CENTER_VERTICAL);
        TextView t=text(title,15,UI_TEXT);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setLetterSpacing(.08f);top.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(new SettingsIconView(SETTINGS_CHEVRON,UI_MUTED),new LinearLayout.LayoutParams(dp(22),dp(22)));row.addView(top);
        if(subtitle!=null&&!subtitle.isEmpty()){TextView v=text(subtitle,11,UI_MUTED);v.setPadding(0,dp(3),dp(22),0);row.addView(v);}
        row.setOnClickListener(v->{if(settingsAnimator!=null)return;sound(0);action.run();});add(settingsBody,row);
    }
    TextView settingsHint(String title){TextView v=text(title,10,UI_MUTED);v.setLetterSpacing(.10f);return v;}

    // All settings symbols are monochrome vector strokes on a 24 x 24 coordinate grid.
    void drawSettingsIcon(Canvas c,Paint p,int kind,float x,float y,float size,int color){
        int save=c.save();c.translate(x,y);c.scale(size/24f,size/24f);
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        Path path=new Path();
        switch(kind){
            case SETTINGS_GEAR:
                for(int i=0;i<32;i++){double a=-Math.PI/2+Math.PI*2*i/32;float r=(i%4==0||i%4==3)?8.1f:10.2f;float px=12+(float)Math.cos(a)*r,py=12+(float)Math.sin(a)*r;if(i==0)path.moveTo(px,py);else path.lineTo(px,py);}path.close();c.drawPath(path,p);c.drawCircle(12,12,3.5f,p);break;
            case SETTINGS_LAYOUT:
                c.drawRoundRect(2.2f,3.5f,21.8f,20.5f,2,2,p);c.drawLine(2.2f,8.3f,21.8f,8.3f,p);c.drawLine(8.7f,8.3f,8.7f,20.5f,p);break;
            case SETTINGS_LAYERS:
                path.moveTo(12,2.5f);path.lineTo(22,7.5f);path.lineTo(12,12.5f);path.lineTo(2,7.5f);path.close();c.drawPath(path,p);
                path.reset();path.moveTo(2,11.4f);path.lineTo(12,16.4f);path.lineTo(22,11.4f);path.moveTo(2,15.4f);path.lineTo(12,20.4f);path.lineTo(22,15.4f);c.drawPath(path,p);break;
            case SETTINGS_GAMEPAD:
                path.moveTo(7,6.4f);path.lineTo(17,6.4f);path.cubicTo(19.8f,6.4f,21.1f,8.9f,21.7f,12);path.lineTo(22.7f,17.2f);path.cubicTo(23.2f,20.1f,20.9f,20.6f,19.2f,18.7f);path.lineTo(16.2f,15.4f);path.lineTo(7.8f,15.4f);path.lineTo(4.8f,18.7f);path.cubicTo(3.1f,20.6f,.8f,20.1f,1.3f,17.2f);path.lineTo(2.3f,12);path.cubicTo(2.9f,8.9f,4.2f,6.4f,7,6.4f);path.close();c.drawPath(path,p);
                c.drawLine(5.5f,11.4f,11.1f,11.4f,p);c.drawLine(8.3f,8.6f,8.3f,14.2f,p);c.drawCircle(16,10.2f,.75f,p);c.drawCircle(19,12.5f,.75f,p);break;
            case SETTINGS_BACK:
                path.moveTo(12,3);path.lineTo(21,3);path.lineTo(21,21);path.lineTo(12,21);path.moveTo(16,12);path.lineTo(2.5f,12);path.moveTo(7.5f,7);path.lineTo(2.5f,12);path.lineTo(7.5f,17);c.drawPath(path,p);break;
            case SETTINGS_CHEVRON:
                path.moveTo(9,5);path.lineTo(16,12);path.lineTo(9,19);c.drawPath(path,p);break;
        }
        p.setStyle(Paint.Style.FILL);c.restoreToCount(save);
    }
    final class SettingsIconView extends View{
        final int kind,color;final Paint iconPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        SettingsIconView(int kind,int color){super(MainActivity.this);this.kind=kind;this.color=color;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float size=Math.min(getWidth(),getHeight())*.82f;drawSettingsIcon(c,iconPaint,kind,(getWidth()-size)/2,(getHeight()-size)/2,size,color);}
    }
    final class SettingsTabView extends View{
        final int index;final Paint tabPaint=new Paint(Paint.ANTI_ALIAS_FLAG);float expansion;
        SettingsTabView(int i){super(MainActivity.this);index=i;setId(View.generateViewId());setFocusable(true);setClickable(true);setContentDescription(SETTINGS_LABELS[i]);setOnClickListener(v->requestSettingsTab(index));}
        void prepareText(){tabPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));tabPaint.setTextSize(dp(12));tabPaint.setStyle(Paint.Style.FILL);}
        float titleWidth(){prepareText();String title=SETTINGS_LABELS[index];return tabPaint.measureText(title)+dp(1.35f)*(title.length()-1);}
        int desiredWidth(float value){return dp(44)+Math.round((titleWidth()+dp(18))*value);}
        void expand(float value){expansion=Math.max(0,Math.min(1,value));invalidate();}
        @Override protected void onFocusChanged(boolean focused,int direction,Rect previous){super.onFocusChanged(focused,direction,previous);invalidate();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight(),cy=h/2f;
            if(expansion>.01f||isFocused()){
                tabPaint.setStyle(Paint.Style.STROKE);tabPaint.setStrokeWidth(Math.max(1,dp(.7f)));tabPaint.setColor(isFocused()?UI_ICE:0xff697477);tabPaint.setAlpha(isFocused()?255:Math.round(220*expansion));
                c.drawRoundRect(dp(2),dp(7),w-dp(2),h-dp(3),dp(17),dp(17),tabPaint);
                if(expansion>.01f){tabPaint.setColor(UI_ICE);tabPaint.setAlpha(Math.round(185*expansion));float half=Math.min(w*.33f,dp(48));c.drawLine(w/2-half,dp(2),w/2+half,dp(2),tabPaint);}
            }
            float size=dp(19),center=w/2f+(dp(19)-w/2f)*expansion;
            drawSettingsIcon(c,tabPaint,index,center-size/2,cy-size/2+dp(1),size,expansion>.45f||isFocused()?UI_TEXT:UI_MUTED);
            if(expansion>.02f){
                prepareText();tabPaint.setColor(UI_TEXT);tabPaint.setAlpha(Math.round(255*expansion));float x=center+size/2+dp(9),baseline=cy-(tabPaint.ascent()+tabPaint.descent())/2+dp(1);
                int save=c.save();c.clipRect(x,0,w-dp(7),h);String title=SETTINGS_LABELS[index];for(int i=0;i<title.length();i++){String letter=title.substring(i,i+1);c.drawText(letter,x,baseline,tabPaint);x+=tabPaint.measureText(letter)+dp(1.35f);}c.restoreToCount(save);
            }
        }
    }
    // Only the small tab strip changes geometry each frame. The surrounding layout is untouched.
    final class SettingsNav extends ViewGroup {
        SettingsNav(){super(MainActivity.this);setClipChildren(true);setClipToPadding(true);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            setMeasuredDimension(MeasureSpec.getSize(widthSpec),MeasureSpec.getSize(heightSpec));
            for(int i=0;i<getChildCount();i++){
                SettingsTabView v=(SettingsTabView)getChildAt(i);
                v.measure(MeasureSpec.makeMeasureSpec(v.desiredWidth(v.expansion),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(getMeasuredHeight(),MeasureSpec.EXACTLY));
            }
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){layoutTabs();}
        void layoutTabs(){
            if(getWidth()<=0||getHeight()<=0)return;
            int gap=dp(6),total=gap*Math.max(0,getChildCount()-1);
            for(int i=0;i<getChildCount();i++){SettingsTabView v=(SettingsTabView)getChildAt(i);total+=v.desiredWidth(v.expansion);}
            int x=Math.max(0,(getWidth()-total)/2);
            for(int i=0;i<getChildCount();i++){
                SettingsTabView v=(SettingsTabView)getChildAt(i);int w=v.desiredWidth(v.expansion),h=getHeight();
                if(v.getMeasuredWidth()!=w||v.getMeasuredHeight()!=h)v.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
                v.layout(x,0,x+w,h);x+=w+gap;
            }
            invalidate();
        }
    }
    void requestSettingsTab(int tab){
        if(!settingsOpen||!settingsTabsVisible)return;
        if(settingsAnimator!=null){queuedSettingsTab=tab;return;}
        if(tab==settingsTab)return;
        sound(0);showSettings(tab);
    }
    void applySettingsTabs(int tab){for(int i=0;i<settingsTabs.length;i++){SettingsTabView v=settingsTabs[i];if(v!=null){v.setSelected(i==tab);v.expand(i==tab?1f:0f);}}if(settingsNav!=null)settingsNav.layoutTabs();}
    void settingsDivider(LinearLayout parent){View line=new View(this);line.setBackgroundColor(0xff343c40);parent.addView(line,new LinearLayout.LayoutParams(-1,Math.max(1,dp(.6f))));}

    // This shell is created once per visit. Tab changes never replace the Activity content view.
    void createSettingsShell(){
        stopPreview();hub.cancelAnimations();
        settingsFrame=new FrameLayout(this);settingsFrame.setBackgroundColor(UI_BG);
        settingsBackdrop=new ImageView(this);settingsBackdrop.setImageBitmap(wallpaper);settingsBackdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);settingsFrame.addView(settingsBackdrop,new FrameLayout.LayoutParams(-1,-1));
        View veil=new View(this);veil.setBackgroundColor(0x65000000);settingsFrame.addView(veil,new FrameLayout.LayoutParams(-1,-1));
        settingsRoot=vertical();settingsRoot.setPadding(dp(22),dp(7),dp(22),0);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(new SettingsIconView(SETTINGS_GEAR,UI_TEXT),new LinearLayout.LayoutParams(dp(25),dp(25)));
        TextView label=text("ZIMA CONFIGURAÇÕES",14,UI_TEXT);label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));label.setLetterSpacing(.16f);label.setPadding(dp(7),0,0,0);header.addView(label,new LinearLayout.LayoutParams(-2,-2));settingsRoot.addView(header,new LinearLayout.LayoutParams(-1,dp(30)));
        LinearLayout panel=vertical();panel.setBackground(settingsShape(0xff101214,0xff343c40,0));
        FrameLayout navSlot=new FrameLayout(this);settingsNav=new SettingsNav();
        for(int i=0;i<SETTINGS_LABELS.length;i++){SettingsTabView v=new SettingsTabView(i);settingsTabs[i]=v;v.expand(i==settingsTab?1f:0f);settingsNav.addView(v,new ViewGroup.LayoutParams(-2,-2));}
        FrameLayout.LayoutParams navLp=new FrameLayout.LayoutParams(-1,dp(39),Gravity.CENTER);navSlot.addView(settingsNav,navLp);
        settingsSubheading=text("",14,UI_TEXT);settingsSubheading.setGravity(Gravity.CENTER);settingsSubheading.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));settingsSubheading.setLetterSpacing(.12f);settingsSubheading.setVisibility(View.GONE);navSlot.addView(settingsSubheading,new FrameLayout.LayoutParams(-1,-1));
        panel.addView(navSlot,new LinearLayout.LayoutParams(-1,dp(52)));settingsDivider(panel);
        settingsPageHost=new FrameLayout(this){
            @Override public boolean onInterceptTouchEvent(MotionEvent e){return settingsAnimator!=null||super.onInterceptTouchEvent(e);}
            @Override public boolean onTouchEvent(MotionEvent e){return settingsAnimator!=null||super.onTouchEvent(e);}
        };
        settingsPageHost.setBackgroundColor(0xff101214);settingsPageHost.setClipChildren(true);settingsPageHost.setClipToPadding(true);panel.addView(settingsPageHost,new LinearLayout.LayoutParams(-1,0,1));settingsDivider(panel);
        FrameLayout footer=new FrameLayout(this);
        TextView hint=settingsHint("↑ ↓  NAVEGAR     A  SELECIONAR     B  VOLTAR");hint.setGravity(Gravity.CENTER);footer.addView(hint,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout backButton=new LinearLayout(this);backButton.setGravity(Gravity.CENTER);backButton.setPadding(dp(8),0,dp(12),0);backButton.setFocusable(true);backButton.setClickable(true);backButton.setContentDescription("Voltar");
        StateListDrawable backBg=new StateListDrawable();backBg.addState(new int[]{android.R.attr.state_focused},settingsShape(0xff18282d,UI_ICE,5));backBg.addState(new int[]{},settingsShape(0x00000000,0,5));backButton.setBackground(backBg);
        backButton.addView(new SettingsIconView(SETTINGS_BACK,UI_MUTED),new LinearLayout.LayoutParams(dp(25),dp(25)));TextView backLabel=settingsHint("VOLTAR");backLabel.setPadding(dp(6),0,0,0);backButton.addView(backLabel);backButton.setOnClickListener(v->navigateSettingsBack());
        FrameLayout.LayoutParams backLp=new FrameLayout.LayoutParams(-2,-1,Gravity.RIGHT|Gravity.CENTER_VERTICAL);footer.addView(backButton,backLp);panel.addView(footer,new LinearLayout.LayoutParams(-1,dp(35)));
        settingsRoot.addView(panel,new LinearLayout.LayoutParams(-1,0,1));settingsFrame.addView(settingsRoot,new FrameLayout.LayoutParams(-1,-1));setContentView(settingsFrame);immersive();
    }
    void navigateSettingsBack(){
        if(!settingsOpen)return;
        queuedSettingsTab=-1;finishSettingsTransition();Runnable back=settingsBackAction;
        if(back!=null){if(!settingsTabsVisible)sound(3);back.run();}else closeSettings();
    }
    void finishSettingsTransition(){
        if(settingsAnimator!=null){android.animation.ValueAnimator a=settingsAnimator;settingsAnimator=null;a.removeAllUpdateListeners();a.removeAllListeners();a.cancel();}
        if(settingsPageHost!=null&&settingsScroll!=null){for(int i=settingsPageHost.getChildCount()-1;i>=0;i--)if(settingsPageHost.getChildAt(i)!=settingsScroll)settingsPageHost.removeViewAt(i);settingsScroll.setTranslationX(0);settingsScroll.setFocusable(true);settingsScroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);}
        if(settingsTabsVisible)applySettingsTabs(settingsTab);
    }
    LinearLayout screen(String title,Runnable back,boolean tabs,int previousTab){
        boolean existing=settingsOpen&&settingsFrame!=null;
        boolean wasTabs=settingsTabsVisible;String oldTitle=settingsPageTitle;
        finishSettingsTransition();queuedSettingsTab=-1;
        settingsOpen=true;settingsBackAction=back;settingsTabsVisible=tabs;settingsPageTitle=title;
        if(!existing)createSettingsShell();
        settingsNav.setVisibility(tabs?View.VISIBLE:View.INVISIBLE);settingsSubheading.setVisibility(tabs?View.GONE:View.VISIBLE);settingsSubheading.setText(title);
        ScrollView outgoing=settingsScroll;boolean same=existing&&wasTabs==tabs&&oldTitle.equals(title)&&(!tabs||previousTab==settingsTab);
        int oldY=same&&outgoing!=null?outgoing.getScrollY():0;
        settingsScroll=new ScrollView(this);settingsScroll.setFillViewport(true);settingsScroll.setClipToPadding(false);settingsScroll.setBackgroundColor(0xff101214);settingsScroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        settingsBody=vertical();settingsBody.setPadding(dp(22),dp(9),dp(22),dp(12));settingsScroll.addView(settingsBody,new ScrollView.LayoutParams(-1,-2));
        final ScrollView incoming=settingsScroll;
        final boolean animate=existing&&!same&&outgoing!=null&&settingsPageHost.getWidth()>0;
        if(!animate){settingsPageHost.removeAllViews();settingsPageHost.addView(incoming,new FrameLayout.LayoutParams(-1,-1));applySettingsTabs(settingsTab);if(oldY>0)incoming.post(()->incoming.scrollTo(0,oldY));}
        else{
            // Two opaque panels slide edge-to-edge; the common frame never fades or moves.
            final float direction=wasTabs&&tabs?(settingsTab>previousTab?1f:-1f):(tabs?-1f:1f);
            final int width=settingsPageHost.getWidth();
            outgoing.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);outgoing.setFocusable(false);incoming.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);incoming.setFocusable(false);
            incoming.setTranslationX(direction*width);settingsPageHost.addView(incoming,new FrameLayout.LayoutParams(-1,-1));
            if(tabs&&wasTabs){applySettingsTabs(previousTab);}else applySettingsTabs(settingsTab);
            if(tabs)for(int i=0;i<settingsTabs.length;i++)settingsTabs[i].setSelected(i==settingsTab);
            settingsAnimator=android.animation.ValueAnimator.ofFloat(0,1);settingsAnimator.setDuration(320);settingsAnimator.setInterpolator(new android.view.animation.PathInterpolator(.25f,.1f,.25f,1f));
            settingsAnimator.addUpdateListener(a->{float t=(float)a.getAnimatedValue();outgoing.setTranslationX(-direction*width*t);incoming.setTranslationX(direction*width*(1-t));if(tabs&&wasTabs){settingsTabs[previousTab].expand(1-t);settingsTabs[settingsTab].expand(t);settingsNav.layoutTabs();}});
            settingsAnimator.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator a){
                if(settingsAnimator!=a)return;settingsAnimator=null;settingsPageHost.removeView(outgoing);incoming.setTranslationX(0);incoming.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);incoming.setFocusable(true);if(tabs)applySettingsTabs(settingsTab);
                int next=queuedSettingsTab;queuedSettingsTab=-1;if(next>=0&&next!=settingsTab&&settingsOpen&&settingsTabsVisible)requestSettingsTab(next);
                else if(!tabs&&!incoming.isInTouchMode())incoming.requestFocus();
            }});
            settingsAnimator.start();
        }
        if(tabs&&!settingsFrame.isInTouchMode())settingsTabs[settingsTab].requestFocus();
        else if(!tabs&&!animate&&!settingsFrame.isInTouchMode())incoming.post(()->{if(settingsScroll==incoming)incoming.requestFocus();});
        return settingsBody;
    }
    LinearLayout screen(String title,Runnable back,boolean tabs){return screen(title,back,tabs,settingsTab);}
    void closeSettings(){
        queuedSettingsTab=-1;finishSettingsTransition();settingsOpen=false;registration=null;choosingApp=false;settingsBody=null;settingsScroll=null;settingsRoot=null;settingsFrame=null;settingsPageHost=null;settingsNav=null;settingsSubheading=null;settingsBackdrop=null;settingsBackAction=null;settingsTabsVisible=false;settingsPageTitle="";Arrays.fill(settingsTabs,null);
        android.view.ViewParent parent=hub.getParent();if(parent instanceof android.view.ViewGroup)((android.view.ViewGroup)parent).removeView(hub);setContentView(hub);hub.requestFocus();hub.fade=1;hub.platformPosition=platform;hub.resetListPosition();immersive();sound(3);
    }
    void showSettings(int tab){
        int previous=settingsTab;
        settingsTab=tab;registration=null;choosingApp=false;screen("CONFIGURAÇÕES",this::closeSettings,true,previous);
        if(tab==0){heading("BIBLIOTECA");for(int i=0;i<platformCount;i++){final int n=i;row("Pasta  "+SHORT[n],folderLabel(prefs.getString(key(n),null)),()->chooseFolder(n));}
            row("+  Cadastrar emulador","Adicione uma plataforma sem instalar outra versão do Zima.",()->showRegistration(-1));
            if(platformCount>0){heading("GERENCIAR EMULADORES");for(int i=0;i<platformCount;i++){final int n=i;row("Excluir cadastro  •  "+SHORT[n],"Remove apenas o cadastro do Zima.",()->confirmRemovePlatform(n));if(format(n)<0)row("Editar cadastro  •  "+SHORT[n],packages[n],()->showRegistration(n));}}
            row("Atualizar biblioteca","Procura jogos nas pastas autorizadas.",()->{autoCache.evictAll();artDone.clear();panelMissing.clear();for(int i=0;i<platformCount;i++)scan(i);toast("Biblioteca atualizada");});
            row("Arquivos ignorados", "Mostra arquivos com extensão reconhecida que não passaram na leitura ou validação.",this::showIgnoredRoms);
            heading("APLICATIVO");row("Sons de navegação",soundEnabled?"Ativados":"Desativados",()->{soundEnabled=!soundEnabled;if(!soundEnabled)stopNavigationSound();prefs.edit().putBoolean("sound",soundEnabled).apply();showSettings(0);});
            row("Áudio de apresentação",previewEnabled?"Automático":"Manual",()->{previewEnabled=!previewEnabled;prefs.edit().putBoolean("preview_audio",previewEnabled).apply();showSettings(0);});
            if(hasPsp())row("Edição do PPSSPP","Automático ou edição instalada",this::pspDialog);row("Sair do Zima Hub",null,this::finish);
        }else if(tab==1){heading("MODO DE BIBLIOTECA");row((layoutMode==1?"●  ":"○  ")+"01 / XMB clássico","Consoles na horizontal; jogos na vertical.",()->setLayout(1));row((layoutMode==2?"●  ":"○  ")+"02 / Coverflow","Catálogo de capas verticais com profundidade e perspectiva.",()->setLayout(2));row((layoutMode==3?"●  ":"○  ")+"03 / Cinematic","Um painel em tela cheia por jogo. A: jogar; X: detalhes.",()->setLayout(3));
            info("Coverflow: as artes originais das ISOs costumam ser horizontais. Podem aparecer cortadas ou com proporções inadequadas; personalize capas verticais na aba Jogo. O Zima preserva a proporção da imagem.");
            heading("APARÊNCIA");row("Trocar papel de parede","Imagem de fundo da biblioteca e reserva para jogos sem banner.",()->chooseImage(WALLPAPER));row("Restaurar papel de parede",null,()->{new File(getFilesDir(),"wallpaper.jpg").delete();wallpaper=BitmapFactory.decodeResource(getResources(),R.drawable.wallpaper);if(settingsBackdrop!=null)settingsBackdrop.setImageBitmap(wallpaper);hub.invalidate();toast("Fundo original restaurado");});
            row("Escurecimento do fundo",Math.round(shade*100)+"%",this::shadeDialog);row("Tamanho dos ícones",Math.round(iconScale*100)+"%",this::iconSizeDialog);
         }else if(tab==2){heading("ÍCONES");info("Use PNG transparente, de preferência 256 × 256. Os ícones exibidos correspondem aos emuladores cadastrados na biblioteca.");if(platformCount==0)info("Nenhum emulador cadastrado. Abra Geral para adicionar uma plataforma.");for(int i=0;i<platformCount;i++){final int n=i;row("Trocar ícone • "+SHORT[n],customLogos[n]?"Imagem personalizada":"Padrão",()->{pendingIcon=platformIds[n];chooseImage(PLATFORM_ICON);});row("Restaurar ícone • "+SHORT[n],null,()->{platformIconFile(n).delete();customLogos[n]=false;logos[n]=defaultLogo(n);hub.invalidate();showSettings(2);});}
        }else{heading("CONFIGURAÇÕES VISUAIS E ÍCONES DOS JOGOS");Game g=gameAt(platform);if(g==null){info("Selecione um jogo na biblioteca para personalizar as artes.");return;}heading(g.name);info(g.filename+"  /  "+NAMES[g.system]);row("Banner / painel","Imagem panorâmica, preferencialmente 2408 × 1080.",()->pickArt(g,BANNER));row("Restaurar banner", "Usa a arte da ROM se disponível.",()->resetArt(g,"banner"));row("Capa vertical","Preferência: proporção 2:3, por exemplo 600 × 900.",()->pickArt(g,POSTER));row("Restaurar capa vertical",null,()->resetArt(g,"poster"));row("Imagem do título","PNG transparente recomendado. Substitui o nome na interface.",()->pickArt(g,TITLE_ART));row("Restaurar título em texto",null,()->resetArt(g,"title"));row("Ícone / capa do XMB","Arte horizontal do jogo.",()->pickArt(g,COVER));row("Restaurar ícone do jogo",null,()->{coverFile(g).delete();coverCache.remove(g.uri.toString());coverChecked.remove(g.uri.toString());manualMissing.add(g.uri.toString());hub.invalidate();toast("Ícone original restaurado");});}
    }
    void showIgnoredRoms(){
        screen("ARQUIVOS IGNORADOS",()->showSettings(0),false);
        info("Relatório da última leitura. Atualize a biblioteca e aguarde a conclusão. Arquivos com extensões não cadastradas não são incluídos.");
        for(int i=0;i<platformCount;i++){
            heading(SHORT[i]);
            ArrayList<String> list=ignoredRomReports.get(platformIds[i]);
            if(loading[i]){info("Leitura em andamento.");continue;}
            if(list==null){info("Ainda não há relatório.");continue;}
            if(list.isEmpty()){info("Nenhum arquivo rejeitado na validação.");continue;}
            info(list.size()+" arquivo(s) não reconhecido(s) ou inacessível(is)"+(list.size()==1000?" (limite do relatório)":"")+".");
            for(String name:list)info(name);
        }
    }
    void setLayout(int mode){layoutMode=mode;prefs.edit().putInt("layout_mode",mode).apply();hub.resetListPosition();showSettings(1);if(mode==2)toast("Capas de ISO podem ser horizontais. Personalize na aba Jogo para melhor apresentação.");}
    EditText field(String hint,String val){EditText e=new EditText(this);e.setTextColor(UI_TEXT);e.setHintTextColor(UI_MUTED);e.setTextSize(16);e.setSingleLine(true);e.setHint(hint);e.setText(val);e.setPadding(dp(12),dp(8),dp(12),dp(8));e.setBackground(focusBg());return e;}
    void captureRegistration(Registration r){if(r.nameInput!=null)r.name=r.nameInput.getText().toString();if(r.extInput!=null)r.ext=r.extInput.getText().toString();}
    void showRegistration(int edit){Registration r=new Registration();r.edit=edit;if(edit>=0&&edit<platformCount){r.name=SHORT[edit];r.pkg=packages[edit];r.ext=extensions[edit];r.tree=prefs.getString(key(edit),"");}registration=r;drawRegistration(r);}
    void drawRegistration(Registration r){choosingApp=false;screen("CADASTRAR EMULADOR",()->{registration=null;showSettings(0);},false);registration=r;info("Escolha um emulador instalado com perfil de integração conhecido. O Zima preenche as extensões permitidas e verifica a pasta. Instale os emuladores separadamente.");
        heading("IDENTIFICAÇÃO");r.nameInput=field("Ex.: PlayStation 2",r.name);add(settingsBody,r.nameInput);
        r.appText=control(r.pkg.isEmpty()?"Escolher aplicativo instalado":r.pkg,()->{captureRegistration(r);chooseApp(r);});add(settingsBody,r.appText);
        heading("ARQUIVOS");r.extInput=field("Extensões: iso, chd, cue",r.ext);if(!r.pkg.isEmpty()&&EmulatorProfiles.forPackage(r.pkg)!=null){r.extInput.setEnabled(false);r.extInput.setText(EmulatorProfiles.forPackage(r.pkg).extensions);}add(settingsBody,r.extInput);info("ZIP e RAR aparecem em todas as plataformas. A abertura direta depende do emulador; alguns exigem extração prévia.");r.folderText=control(folderLabel(r.tree),()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);try{startActivityForResult(i,REGISTER_FOLDER);}catch(Exception e){toast("Seletor de pasta indisponível");}});add(settingsBody,r.folderText);
        info("Crie uma subpasta de jogos dentro de Download. O Android 11+ não permite selecionar a raiz de Download ou Android/data.");heading("ÍCONE");r.iconText=control(r.icon==null?"Escolher imagem (opcional)":"Imagem escolhida ✓",()->chooseImage(REGISTER_ICON));add(settingsBody,r.iconText);row("Salvar cadastro", "Valida pasta, extensão e método de abertura da ROM.",()->saveRegistration(r));
    }
    void chooseApp(Registration r){
        choosingApp=true;screen("ESCOLHER APLICATIVO",()->drawRegistration(r),false);registration=r;
        LinkedHashSet<String> candidates=new LinkedHashSet<>(Arrays.asList(EmulatorProfiles.KNOWN_PACKAGES));if(r.edit>=0&&!r.pkg.isEmpty())candidates.add(r.pkg);
        int available=0;info("Somente emuladores instalados com perfil de integração conhecido e ainda não cadastrados são exibidos. Cadastros genéricos antigos podem ser mantidos.");
        for(String pkg:candidates){if(!installed(pkg)||duplicatePackage(pkg,r.edit)||EmulatorProfiles.complex(pkg))continue;available++;EmulatorProfiles.Spec spec=EmulatorProfiles.forPackage(pkg);String label=pkg;try{label=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString();}catch(Exception ignored){}final String appLabel=label;row(appLabel,spec!=null?"Perfil integrado • "+pkg:pkg,()->{r.pkg=pkg;if(spec!=null){r.name=EmulatorProfiles.isPsp(pkg)?"PSP":pkg.equals(DOLPHIN)?"Dolphin":spec.name;r.ext=spec.extensions;}else if(r.name.isEmpty())r.name=appLabel;drawRegistration(r);});}
        if(available==0)info("Nenhum emulador compatível disponível para cadastrar. Instale um dos perfis suportados ou exclua um cadastro existente.");
    }
    void saveRegistration(Registration r){
        if(r.saving)return;if(r.iconLoading){toast("A imagem ainda está sendo importada.");return;}captureRegistration(r);String name=r.name.trim(),ext=EmulatorProfiles.currentExtensions(r.pkg,r.ext);
        if(name.isEmpty()||name.length()>60||r.pkg.isEmpty()||r.tree.isEmpty()||ext.isEmpty()){toast("Informe um nome de até 60 caracteres, aplicativo, pasta e extensões válidas.");return;}
        if(EmulatorProfiles.complex(r.pkg)||!installed(r.pkg)||duplicatePackage(r.pkg,r.edit)||!EmulatorProfiles.nameAllowed(name,r.pkg)||(EmulatorProfiles.forPackage(r.pkg)==null&&!(r.edit>=0&&r.pkg.equals(packages[r.edit])))){toast("Escolha um emulador instalado e compatível.");return;}
        if(r.edit<0&&platformCount>=MAX_PLATFORMS){toast("Limite de 64 plataformas atingido.");return;}
        for(int n=0;n<platformCount;n++)if(n!=r.edit&&name.equalsIgnoreCase(SHORT[n])){toast("Já existe uma plataforma com este nome.");return;}
        r.saving=true;toast("Verificando pasta e compatibilidade…");String pkg=r.pkg,tree=r.tree;int sys=r.edit<0?platformCount:r.edit;final int stableId=r.edit<0?nextPlatformId:platformIds[sys];final int kind=EmulatorProfiles.format(pkg);Bitmap chosenIcon=r.icon;
        worker.execute(()->{String problem=null;try{Uri t=Uri.parse(tree);Uri sample=firstRom(t,DocumentsContract.getTreeDocumentId(t),ext,kind,new HashSet<>(),0);if(sample==null)problem="Nenhum arquivo compatível encontrado. Confira as extensões e a pasta.";else if(customLaunch(pkg,sample)==null)problem="O aplicativo não anuncia um método de abertura externa compatível. Escolha outro emulador.";}catch(Exception e){problem="Não foi possível acessar a pasta ou validar o emulador.";}final String err=problem;runOnUiThread(()->{if(isDestroyed()||registration!=r)return;r.saving=false;if(err!=null){drawRegistration(r);toast(err);return;}if(chosenIcon!=null){try{atomicImage(iconFileById(stableId),chosenIcon,true);}catch(IOException e){toast("Não foi possível salvar o ícone.");return;}}if(r.edit<0){platformIds[sys]=nextPlatformId++;platformCount++;}NAMES[sys]=SHORT[sys]=name;packages[sys]=EmulatorProfiles.isPsp(pkg)?"":pkg;extensions[sys]=ext;FOLDERS[sys]="Download";if(chosenIcon!=null){logos[sys]=chosenIcon;customLogos[sys]=true;}else if(!customLogos[sys])logos[sys]=defaultLogo(sys);library.get(sys).clear();prefs.edit().putString(key(sys),tree).apply();if(kind==0)prefs.edit().putString("psp_package",pkg).apply();savePlatforms();selected[sys]=0;scan(sys);registration=null;showSettings(0);toast("Emulador cadastrado. A abertura depende da versão instalada.");});});
    }
    boolean duplicatePackage(String pkg,int except){for(int n=0;n<platformCount;n++)if(n!=except&&EmulatorProfiles.sameFamily(pkg,packages[n]))return true;return false;}
    boolean compatibleRom(Uri uri,String name,int kind){if(kind<0&&!EmulatorProfiles.archive(name)&&!Arrays.asList("iso","exe","psexe").contains(EmulatorProfiles.extension(name)))return true;try{ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(uri,"r");if(fd==null)return false;try(FileInputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){return RomArt.compatible(new RomArt.Raw(in.getChannel()),kind,name);}}catch(Exception e){return false;}}
    Uri firstRom(Uri tree,String id,String ext,int kind,Set<String> seen,int depth)throws Exception{
        if(depth>12||seen.size()>2000||!seen.add(id))return null;ArrayList<String> dirs=new ArrayList<>();Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};try(Cursor c=getContentResolver().query(children,cols,null,null,null)){if(c==null)throw new IOException();while(c.moveToNext()){String child=c.getString(0),name=c.getString(1);if(child==null||name==null)continue;if(DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))){if(!name.startsWith("."))dirs.add(child);}else if(EmulatorProfiles.matches(name,ext)){Uri u=DocumentsContract.buildDocumentUriUsingTree(tree,child);if(compatibleRom(u,name,kind))return u;}}}for(String d:dirs){Uri u=firstRom(tree,d,ext,kind,seen,depth+1);if(u!=null)return u;}return null;
    }

    final class HubView extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final TextPaintCompat textPaint=new TextPaintCompat();
        final Typeface normal=Typeface.create("sans-serif-light",Typeface.NORMAL),medium=Typeface.create("sans-serif-medium",Typeface.NORMAL),bold=Typeface.create("sans-serif-medium",Typeface.BOLD);
        final int ice=Color.rgb(113,220,247),white=Color.rgb(240,249,255),muted=Color.rgb(153,177,191);
        float w=1605,scale=1,x0=155,x1=420,listTop=230,listBottom=640;
        static final float FOCUS_Y=330f, ROW_STEP=100f;
        float scrollPosition=0f,fade=1,platformPosition=0;
        boolean draggingList=false;
        float dragStartPosition;
        final Paint edgeMask=new Paint();
        Shader edgeGradient;
        final PorterDuffColorFilter[] logoTints={new PorterDuffColorFilter(white,PorterDuff.Mode.SRC_IN),new PorterDuffColorFilter(0xff8396a2,PorterDuff.Mode.SRC_IN),new PorterDuffColorFilter(ice,PorterDuff.Mode.SRC_IN)};
        android.animation.ValueAnimator rowAnim,fadeAnim,detailAnim;
        int platformFrom=0;
        float downX,downY;
        long downTime;
        final ArrayList<Hit> hits=new ArrayList<>();
        final class Hit {final RectF rect;final int action;Hit(RectF r,int a){rect=r;action=a;}}
        HubView(){super(MainActivity.this);setFocusable(true);setFocusableInTouchMode(true);setContentDescription("Zima Hub. Esquerda e direita: consoles. Cima e baixo: jogos. A: abrir jogo. Start: configurações.");}
        float clampPosition(float p){return Math.max(0f,Math.min(Math.max(0,library.get(platform).size()-1),p));}
        int focusIndex(){return Math.round(clampPosition(scrollPosition));}
        void cancelListAnimation(){if(rowAnim!=null){rowAnim.cancel();rowAnim=null;}}
        void resetListPosition(){cancelListAnimation();draggingList=false;scrollPosition=clampPosition(selected[platform]);invalidate();}
        void cancelAnimations(){cancelListAnimation();if(fadeAnim!=null)fadeAnim.cancel();if(detailAnim!=null)detailAnim.cancel();fade=1;platformPosition=platform;}
        void animateList(){
            cancelListAnimation();draggingList=false;
            float start=clampPosition(scrollPosition),end=clampPosition(selected[platform]);
            scrollPosition=start;
            if(Math.abs(end-start)<.001f){scrollPosition=end;invalidate();return;}
            // Always resume from the currently displayed position, even during rapid key repeats.
            rowAnim=android.animation.ValueAnimator.ofFloat(start,end);
            rowAnim.setDuration(Math.min(480L,190L+Math.round(55f*Math.abs(end-start))));
            rowAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.35f));
            rowAnim.addUpdateListener(a->{scrollPosition=(float)a.getAnimatedValue();postInvalidateOnAnimation();});
            rowAnim.start();
        }
        void animatePlatform(){platformFrom=Math.max(0,Math.min(platformCount-1,Math.round(platformPosition)));resetListPosition();if(fadeAnim!=null)fadeAnim.cancel();float from=platformPosition;fadeAnim=android.animation.ValueAnimator.ofFloat(0,1);fadeAnim.setDuration(layoutMode==3?420:300);fadeAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.35f));fadeAnim.addUpdateListener(a->{float t=(float)a.getAnimatedValue();fade=.18f+.82f*t;platformPosition=from+(platform-from)*t;postInvalidateOnAnimation();});fadeAnim.start();}
        void dragList(float dy){
            scrollPosition=clampPosition(dragStartPosition-dy/(layoutMode==2?Math.min(w*.27f,370):layoutMode==3?720:ROW_STEP));
            int next=focusIndex();if(next!=selected[platform]){selected[platform]=next;sound(0);}
            postInvalidateOnAnimation();
        }
        void animateDetails(){if(detailAnim!=null)detailAnim.cancel();detailAnim=android.animation.ValueAnimator.ofFloat(.15f,1);detailAnim.setDuration(230);detailAnim.addUpdateListener(a->{detailFade=(float)a.getAnimatedValue();invalidate();});detailAnim.start();}
        int alpha(int color,float a){return (color&0x00ffffff)|((int)(Color.alpha(color)*Math.max(0,Math.min(1,a)))<<24);}
        void rect(Canvas c,float l,float t,float r,float b,int color){paint.setStyle(Paint.Style.FILL);paint.setColor(color);c.drawRect(l,t,r,b,paint);}
        void round(Canvas c,RectF r,float radius,int color){paint.setStyle(Paint.Style.FILL);paint.setColor(color);c.drawRoundRect(r,radius,radius,paint);}
        void stroke(Canvas c,RectF r,float radius,int color,float width){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);paint.setColor(color);c.drawRoundRect(r,radius,radius,paint);paint.setStyle(Paint.Style.FILL);}
        void line(Canvas c,float x,float y,float x2,float y2,int color,float width){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);paint.setStrokeCap(Paint.Cap.ROUND);paint.setColor(color);c.drawLine(x,y,x2,y2,paint);paint.setStyle(Paint.Style.FILL);}
        void label(Canvas c,String s,float x,float y,float size,int color,Typeface tf,float max){
            paint.setTypeface(tf);paint.setTextSize(size);paint.setStyle(Paint.Style.FILL);paint.setColor(color);paint.setTextAlign(Paint.Align.LEFT);
            if(max>0){textPaint.setTypeface(tf);textPaint.setTextSize(size);s=TextUtils.ellipsize(s,textPaint,max,TextUtils.TruncateAt.END).toString();}
            c.drawText(s,x,y,paint);
        }
        void center(Canvas c,String s,float x,float y,float size,int color,Typeface tf){paint.setTypeface(tf);paint.setTextSize(size);float width=paint.measureText(s);label(c,s,x-width/2,y,size,color,tf,0);}
        void bitmap(Canvas c,Bitmap b,RectF dest,boolean crop){bitmap(c,b,dest,crop,1f);}
        void bitmap(Canvas c,Bitmap b,RectF dest,boolean crop,float opacity){
            if(b==null||b.isRecycled())return;paint.setColor(Color.WHITE);paint.setAlpha(Math.round(255*Math.max(0f,Math.min(1f,opacity))));paint.setStyle(Paint.Style.FILL);
            float f=crop?Math.max(dest.width()/b.getWidth(),dest.height()/b.getHeight()):Math.min(dest.width()/b.getWidth(),dest.height()/b.getHeight());
            float bw=b.getWidth()*f,bh=b.getHeight()*f;int save=c.save();c.clipRect(dest);c.drawBitmap(b,null,new RectF(dest.centerX()-bw/2,dest.centerY()-bh/2,dest.centerX()+bw/2,dest.centerY()+bh/2),paint);c.restoreToCount(save);paint.setAlpha(255);
        }
        void consoleIcon(Canvas c,int sys,float x,float y,float size,int color){
            float z=size/2;
            if((customLogos[sys]||format(sys)<0)&&logos[sys]!=null){round(c,new RectF(x-z,y-z,x+z,y+z),size*.08f,0x42000000);bitmap(c,logos[sys],new RectF(x-z,y-z,x+z,y+z),false,Color.alpha(color)/255f);return;}
            if(logos[sys]!=null){
                int rgb=color&0xffffff;paint.setColorFilter(rgb==(white&0xffffff)?logoTints[0]:rgb==(ice&0xffffff)?logoTints[2]:logoTints[1]);
                paint.setColor(Color.WHITE);paint.setAlpha(Color.alpha(color));
                // The supplied icons are pixel art; keep their edges crisp and the background transparent.
                paint.setFilterBitmap(false);
                c.drawBitmap(logos[sys],null,new RectF(x-z,y-z,x+z,y+z),paint);
                paint.setFilterBitmap(true);paint.setColorFilter(null);paint.setAlpha(255);return;
            }
            if(format(sys)<0){round(c,new RectF(x-z*.8f,y-z*.55f,x+z*.8f,y+z*.55f),5,0x88354c55);center(c,SHORT[sys].substring(0,Math.min(3,SHORT[sys].length())).toUpperCase(Locale.ROOT),x,y+size*.12f,size*.3f,color,medium);return;}
            if(format(sys)==0){
                for(int i=0;i<4;i++){c.save();c.rotate(i*90,x,y);Path p=new Path();p.moveTo(x-z*.29f,y-z*.95f);p.lineTo(x+z*.29f,y-z*.95f);p.lineTo(x+z*.42f,y-z*.42f);p.lineTo(x,y-z*.14f);p.lineTo(x-z*.42f,y-z*.42f);p.close();paint.setColor(color);paint.setStyle(Paint.Style.FILL);c.drawPath(p,paint);c.restore();}
            }else{
                Path p=new Path();p.moveTo(x-z*.92f,y-z*.06f);p.cubicTo(x-z*.52f,y-z*.58f,x+z*.04f,y-z*.65f,x+z*.48f,y-z*.24f);p.cubicTo(x+z*.77f,y-z*.24f,x+z*.92f,y-z*.05f,x+z*.98f,y+z*.08f);p.cubicTo(x+z*.66f,y+z*.12f,x+z*.46f,y+z*.1f,x+z*.27f,y+z*.29f);p.lineTo(x+z*.25f,y+z*.6f);p.lineTo(x-z*.06f,y+z*.32f);p.cubicTo(x-z*.44f,y+z*.3f,x-z*.67f,y+z*.08f,x-z*.8f,y+z*.2f);p.lineTo(x-z*.98f,y+z*.48f);p.lineTo(x-z*.96f,y+z*.08f);p.close();paint.setColor(color);paint.setStyle(Paint.Style.FILL);c.drawPath(p,paint);
            }
        }
        void gear(Canvas c,float x,float y){
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.5f);paint.setColor(white);c.drawCircle(x,y,11,paint);c.drawCircle(x,y,4,paint);paint.setStyle(Paint.Style.FILL);
            for(int i=0;i<8;i++){double a=i*Math.PI/4;line(c,x+(float)Math.cos(a)*11,y+(float)Math.sin(a)*11,x+(float)Math.cos(a)*16,y+(float)Math.sin(a)*16,white,3);}
        }
        float axisX(){return platformCount==2?x0+(x1-x0)*platformPosition:x1;}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);if(getHeight()<=0)return;
            scale=getHeight()/720f;w=getWidth()/scale;
            x0=Math.max(104,w*.108f);x1=x0+Math.min(280,w*.19f);
            float safeRight=Math.max(x1+260,w*.64f);safeRight=Math.min(safeRight,w*.69f);
            hits.clear();c.save();c.scale(scale,scale);
            rect(c,0,0,w,720,Color.BLACK);
            if(platformCount==0){bitmap(c,wallpaper,new RectF(0,0,w,720),true);rect(c,0,0,w,720,0xb0000000);header(c);center(c,"BIBLIOTECA VAZIA",w/2,290,32,ice,medium);center(c,"Cadastre um emulador para começar.",w/2,337,23,white,normal);RectF r=new RectF(w/2-180,375,w/2+180,430);round(c,r,4,0xff172a32);stroke(c,r,4,ice,1);center(c,"+  Cadastrar emulador",w/2,409,23,white,medium);hits.add(new Hit(r,-7));footer(c,"A  Configurações     START  Menu");c.restore();return;}
            if(detailGame==null&&layoutMode==3){drawCinematic(c);c.restore();return;}
            bitmap(c,wallpaper,new RectF(0,0,w,720),true);
            if(shade>0)rect(c,0,0,w,720,alpha(Color.BLACK,shade));
            if(detailGame!=null){drawDetails(c);c.restore();return;}
            if(layoutMode==2){drawCatalog(c);c.restore();return;}
            // Only the left edge is shaded; the portrait on the right stays unobstructed.
            paint.setShader(new LinearGradient(0,0,w*.70f,0,new int[]{0xE6000000,0xB0000000,0x00000000},new float[]{0,.58f,1},Shader.TileMode.CLAMP));paint.setStyle(Paint.Style.FILL);c.drawRect(0,0,w*.70f,720,paint);paint.setShader(null);
            gear(c,42,43);hits.add(new Hit(new RectF(12,12,76,76),-1));
            label(c,"Z I M A   H U B",82,43,22,white,medium,0);
            label(c,"B I B L I O T E C A  /  0"+((platformCount==0?0:platform+1)),83,67,12,muted,normal,0);
            for(int sys=Math.max(0,platform-1);sys<Math.min(platformCount,platform+2);sys++){
                float x=platformCount==2?(sys==0?x0:x1):x1+(sys-platformPosition)*(x1-x0);boolean on=sys==platform;
                if(on){paint.setShader(new RadialGradient(x,148,91,new int[]{0x2200C3FF,0x0000C3FF},null,Shader.TileMode.CLAMP));c.drawCircle(x,148,91,paint);paint.setShader(null);}
                consoleIcon(c,sys,x,140,(on?90:73)*iconScale,on?white:0xff8396a2);
                center(c,SHORT[sys],x,199,on?27:23,on?white:muted,medium);
                if(on)line(c,x-23,213,x+23,213,ice,3);
                hits.add(new Hit(new RectF(x-88,94,x+88,223),-10-sys));
            }
            float x=axisX();float right=Math.max(x+240,safeRight);
            right=Math.min(right,w*.72f);
            line(c,x,224,x,625,0x2085DFF7,1.5f);
            ArrayList<Game> games=library.get(platform);int sel=selected[platform];
            if(games.isEmpty()){
                float tx=x-40;float available=Math.max(170,right-tx);
                label(c,loading[platform]?"CARREGANDO":"BIBLIOTECA VAZIA",tx,290,14,ice,medium,available);
                label(c,status[platform],tx,329,24,white,medium,available);
                label(c,FOLDERS[platform],tx,356,15,muted,normal,available);
                RectF button=new RectF(tx,382,Math.min(right,tx+245),434);stroke(c,button,8,0xff5eb9d3,1.6f);label(c,"+  Escolher pasta",tx+16,414,20,white,medium,0);hits.add(new Hit(button,-2));
            }else{
                float pos=clampPosition(scrollPosition);
                int visibleFocus=Math.round(pos);
                // Keep selection fixed at the existing XMB focus height. Only rows scroll.
                float focusW=142*iconScale,focusH=80*iconScale;
                int saved=c.saveLayer(0,listTop,right+8,listBottom,null);
                c.clipRect(0,listTop,right+8,listBottom);
                paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(x-focusW/2,FOCUS_Y,right,FOCUS_Y,
                    new int[]{alpha(0x44224B60,fade),0x00224B60},null,Shader.TileMode.CLAMP));
                c.drawRoundRect(new RectF(x-focusW/2-5,FOCUS_Y-focusH/2-5,right,FOCUS_Y+focusH/2+5),10,10,paint);
                paint.setShader(null);
                line(c,x-focusW/2-8,FOCUS_Y-19,x-focusW/2-8,FOCUS_Y+19,alpha(ice,fade),3);
                // Calculate visible rows from actual animation position, not the destination index.
                int first=Math.max(0,(int)Math.floor(pos+(listTop-FOCUS_Y-65)/ROW_STEP));
                int last=Math.min(games.size()-1,(int)Math.ceil(pos+(listBottom-FOCUS_Y+65)/ROW_STEP));
                for(int j=first;j<=last;j++){
                    float y=FOCUS_Y+(j-pos)*ROW_STEP;
                    if(y<listTop-65||y>listBottom+65)continue;
                    Game g=games.get(j);float distance=Math.abs(j-pos);
                    boolean on=j==visibleFocus;
                    float emphasis=Math.max(0f,1f-distance);
                    float a=fade*(distance<=1f?1f-.34f*distance:Math.max(.33f,.78f-.12f*distance));
                    float iconW=(106+36*emphasis)*iconScale,iconH=(60+20*emphasis)*iconScale;
                    RectF tile=new RectF(x-iconW/2,y-iconH/2,x+iconW/2,y+iconH/2);
                    Bitmap art=getCover(g);
                    if(art!=null)bitmap(c,art,tile,false,a);
                    else{round(c,tile,7,alpha(0xff132532,a));stroke(c,tile,7,alpha(0xff41798b,a),1.3f);consoleIcon(c,platform,x,y-2,iconH*.70f,alpha(ice,a));}
                    if(emphasis>0&&art==null)stroke(c,tile,7,alpha(ice,fade*emphasis),1.2f);
                    float tx=x+iconW/2+20;float available=Math.max(40,right-tx-8);
                    Bitmap titleArt=on?getPanelArt(g,"title"):null;if(titleArt!=null)bitmap(c,titleArt,new RectF(tx,y-28,tx+available,y+12),false,a);else label(c,g.name,tx,y+6-5*emphasis,22+5*emphasis,alpha(white,a),on?medium:normal,available);
                    if(on){String ext=g.filename.substring(g.filename.lastIndexOf('.')+1).toUpperCase(Locale.ROOT);label(c,ext+"  /  "+NAMES[platform],tx,y+27,13,alpha(ice,a*emphasis),normal,available);}
                    RectF hit=new RectF(x-focusW/2-9,Math.max(listTop,y-43*iconScale),right,Math.min(listBottom,y+43*iconScale));if(hit.bottom>hit.top)hits.add(new Hit(hit,j));
                }
                // Alpha mask: remove list pixels at the edges rather than painting a black gradient.
                // This reveals the actual wallpaper under titles, covers and highlights.
                if(edgeGradient==null)edgeGradient=new LinearGradient(0,listTop,0,listBottom,
                    new int[]{0x00ffffff,0xffffffff,0xffffffff,0x00ffffff},
                    new float[]{0f,70f/(listBottom-listTop),1f-86f/(listBottom-listTop),1f},Shader.TileMode.CLAMP);
                if(edgeMask.getShader()==null){edgeMask.setShader(edgeGradient);edgeMask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));}
                c.drawRect(0,listTop,right+8,listBottom,edgeMask);c.restoreToCount(saved);
                label(c,String.format(Locale.ROOT,"%02d / %02d",visibleFocus+1,games.size()),x-32,654,14,muted,medium,0);
                if(loading[platform])label(c,"Atualizando…",x+74,654,14,muted,normal,0);
            }
            line(c,35,669,Math.min(w*.62f,750),669,0x3373BED3,1);
            label(c,"← →  Console     ↑ ↓  Jogos     A  Abrir",37,695,15,0xffb5cad5,normal,Math.min(w*.40f,430));
            float bx=Math.min(w*.40f,445);RectF detailsButton=new RectF(bx,671,bx+140,710);label(c,"X  Detalhes",bx+6,695,15,ice,medium,0);hits.add(new Hit(detailsButton,-3));
            c.restore();
        }
        void header(Canvas c){
            gear(c,42,43);hits.add(new Hit(new RectF(12,12,76,76),-1));
            label(c,"Z I M A   H U B",82,43,22,white,medium,0);label(c,String.format(Locale.ROOT,"B I B L I O T E C A  /  %02d",(platformCount==0?0:platform+1)),83,67,12,muted,normal,0);
        }
        void footer(Canvas c,String controls){rect(c,0,666,w,720,0xe6090e12);line(c,32,666,w-32,666,0x5578d9f1,1);center(c,controls,w/2,698,16,white,normal);}
        void drawGameTitle(Canvas c,Game g,RectF bounds,float maxSize,float a,boolean alignCenter){
            Bitmap art=getPanelArt(g,"title");if(art!=null){if(!alignCenter){float h=bounds.height(),bw=Math.min(bounds.width(),h*art.getWidth()/art.getHeight());bounds=new RectF(bounds.left,bounds.top,bounds.left+bw,bounds.bottom);}bitmap(c,art,bounds,false,a);return;}
            String title=g.name.toUpperCase(new Locale("pt","BR"));paint.setTypeface(medium);paint.setTextSize(maxSize);float size=Math.max(18,Math.min(maxSize,maxSize*bounds.width()/Math.max(1,paint.measureText(title))));
            if(alignCenter)center(c,TextUtils.ellipsize(title,textPaintFor(size),bounds.width(),TextUtils.TruncateAt.END).toString(),bounds.centerX(),bounds.centerY()+size*.34f,size,alpha(white,a),medium);
            else label(c,title,bounds.left,bounds.centerY()+size*.34f,size,alpha(white,a),medium,bounds.width());
        }
        android.text.TextPaint textPaintFor(float size){textPaint.setTextSize(size);textPaint.setTypeface(medium);return textPaint;}
        void emptyScreen(Canvas c){
            label(c,loading[platform]?"CARREGANDO":"BIBLIOTECA VAZIA",w*.25f,300,20,ice,medium,w*.65f);label(c,status[platform],w*.25f,343,26,white,normal,w*.65f);
            RectF r=new RectF(w*.25f,380,w*.25f+280,435);round(c,r,3,0xff172a32);stroke(c,r,3,ice,1);label(c,"+  Escolher pasta",r.left+18,r.top+35,22,white,medium,0);hits.add(new Hit(r,-2));
        }
        void drawCatalog(Canvas c){
            paint.setShader(new LinearGradient(0,0,w,0,new int[]{0xe3000000,0x99000000,0x48000000},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,720,paint);paint.setShader(null);
            header(c);float rail=w*.095f;rect(c,0,90,rail*1.65f,650,0x40060a0d);
            for(int n=Math.max(0,platform-2);n<Math.min(platformCount,platform+3);n++){float y=350+(n-platformPosition)*112;boolean on=n==platform;int col=on?white:muted;float a=on?1:.55f;
                if(on){paint.setShader(new RadialGradient(rail,y,90,new int[]{0x332ed4ff,0x002ed4ff},null,Shader.TileMode.CLAMP));c.drawCircle(rail,y,90,paint);paint.setShader(null);line(c,rail-66,y-25,rail-66,y+25,ice,3);}
                consoleIcon(c,n,rail,y-10,on?88:65,alpha(col,a));center(c,SHORT[n],rail,y+45,on?19:15,alpha(col,a),medium);hits.add(new Hit(new RectF(rail-70,y-55,rail+70,y+55),-10-n));}
            ArrayList<Game> games=library.get(platform);if(games.isEmpty()){emptyScreen(c);footer(c,"↑ ↓  Consoles     ← →  Jogos     A  Jogar     X  Detalhes");return;}
            float pos=clampPosition(scrollPosition),cx=w*.56f,cy=358,coverH=410,coverW=coverH*2/3,step=Math.min(w*.27f,coverW*1.36f);int current=Math.round(pos);
            drawGameTitle(c,games.get(current),new RectF(w*.22f,87,w*.91f,140),30,fade,true);
            ArrayList<Integer> visible=new ArrayList<>();for(int j=Math.max(0,current-2);j<=Math.min(games.size()-1,current+2);j++)visible.add(j);visible.sort((a,b)->Float.compare(Math.abs(b-pos),Math.abs(a-pos)));
            int catalogClip=c.save();c.clipRect(rail*1.65f,145,w,585);for(int j:visible){float d=j-pos,dist=Math.abs(d),a=fade*Math.max(.18f,1-dist*.34f),sz=1-.15f*Math.min(dist,2);float x=cx+d*step,y=cy+Math.min(dist,2)*7;float ww=coverW*sz,hh=coverH*sz;RectF r=new RectF(x-ww/2,y-hh/2,x+ww/2,y+hh/2);
                int saved=c.save();Camera camera=new Camera();Matrix m=new Matrix();camera.save();camera.rotateY(Math.max(-52,Math.min(52,-d*42)));camera.getMatrix(m);camera.restore();m.preTranslate(-x,-y);m.postTranslate(x,y);c.concat(m);
                round(c,new RectF(r.left-6,r.top-6,r.right+6,r.bottom+8),3,alpha(Color.BLACK,a*.85f));round(c,r,3,alpha(0xff15242d,a));Bitmap poster=getPanelArt(games.get(j),"poster");if(poster!=null){bitmap(c,poster,r,true,a);}
                else{consoleIcon(c,platform,x,y-32,Math.min(90,ww*.5f),alpha(ice,a));center(c,SHORT[platform],x,y+40,18,alpha(white,a),medium);}
                if(dist>.04f){paint.setShader(new LinearGradient(r.left,0,r.right,0,d<0?new int[]{0xb0000000,0x00000000}:new int[]{0x00000000,0xb0000000},null,Shader.TileMode.CLAMP));c.drawRect(r,paint);paint.setShader(null);}
                if(dist<.1f)stroke(c,r,2,alpha(ice,.75f*fade),1.4f);c.restoreToCount(saved);
                RectF hit=new RectF(Math.max(rail*1.65f,x-ww*.43f),y-hh/2,x+ww*.43f,y+hh/2);if(hit.width()>0)hits.add(new Hit(hit,j));
            }
            c.restoreToCount(catalogClip);center(c,String.format(Locale.ROOT,"%02d / %02d",current+1,games.size()),cx,610,15,muted,medium);
            RectF detail=new RectF(cx+100,584,cx+240,630);label(c,"X  Detalhes",detail.left,610,17,ice,medium,0);hits.add(new Hit(detail,-3));footer(c,"← →  Escolher jogos     ↑ ↓  Escolher console     A  Jogar     X  Detalhes");
        }
        void drawCinematicPanel(Canvas c,int sys,float shift,float opacity,boolean interactive){
            ArrayList<Game> games=library.get(sys);if(games.isEmpty()){int saved=c.save();c.translate(shift,0);rect(c,0,0,w,720,Color.BLACK);bitmap(c,wallpaper,new RectF(0,0,w,720),true);rect(c,0,0,w,720,0x99000000);label(c,"Sem jogos nesta plataforma",52,210,28,alpha(white,opacity),medium,w*.65f);c.restoreToCount(saved);return;}
            float pos=Math.max(0f,Math.min(Math.max(0,games.size()-1),sys==platform?scrollPosition:selected[sys]));
            int first=(int)Math.floor(pos),last=Math.min(games.size()-1,first+1);
            for(int j=first;j<=last;j++){
                Game g=games.get(j);float offset=(j-pos)*720;int saved=c.save();c.clipRect(0,0,w,720);c.translate(shift,offset);rect(c,0,0,w,720,alpha(Color.BLACK,opacity));Bitmap b=getPanelArt(g,"banner");if(b==null)b=wallpaper;bitmap(c,b,new RectF(0,0,w,720),true,opacity);if(shade>0)rect(c,0,0,w,720,alpha(Color.BLACK,shade*opacity));
                paint.setColor(Color.WHITE);paint.setShader(new LinearGradient(0,0,w*.86f,0,new int[]{alpha(0xe8000000,opacity),alpha(0x98000000,opacity),alpha(0x10000000,opacity)},new float[]{0,.52f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w,720,paint);paint.setShader(null);
                paint.setColor(Color.WHITE);paint.setShader(new LinearGradient(0,0,0,720,new int[]{alpha(0xc0000000,opacity),alpha(0x00000000,opacity),alpha(0x00000000,opacity),alpha(0x8a000000,opacity),alpha(0xc0000000,opacity)},new float[]{0,.18f,.65f,.925f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w,720,paint);paint.setShader(null);
                drawGameTitle(c,g,new RectF(44,113,w*.78f,224),59,opacity,false);
                line(c,45,241,45,291,alpha(ice,opacity),3);label(c,"J O G A R",72,277,40,alpha(ice,opacity),medium,w*.6f);label(c,"D E T A L H E S",72,335,25,alpha(white,opacity),medium,w*.6f);
                label(c,String.format(Locale.ROOT,"%02d / %02d  •  %s",j+1,games.size(),SHORT[sys]),48,610,15,alpha(muted,opacity),normal,w*.62f);c.restoreToCount(saved);
            }
            if(interactive){hits.add(new Hit(new RectF(40+shift,235,w*.48f+shift,300),-4));hits.add(new Hit(new RectF(40+shift,300,w*.48f+shift,354),-3));if(selected[sys]<games.size()-1){for(int n=0;n<2;n++){float y=626+n*9;line(c,w/2-10+shift,y,w/2+shift,y+8,muted,2);line(c,w/2+shift,y+8,w/2+10+shift,y,muted,2);}}}
        }
        void drawCinematic(Canvas c){
            boolean consoleAnimating=fadeAnim!=null&&fadeAnim.isRunning()&&platformFrom!=platform;
            if(consoleAnimating){
                float t=Math.max(0f,Math.min(1f,(fade-.18f)/.82f));
                float direction=platform>platformFrom?1f:-1f;
                // Adjacent opaque pages cover the viewport, including the footer, throughout the slide.
                drawCinematicPanel(c,platformFrom,-direction*w*t,1f,false);
                drawCinematicPanel(c,platform,direction*w*(1f-t),1f,true);
            }else{
                drawCinematicPanel(c,platform,0,1,true);
            }
            header(c);drawConsoleHeader(c);
            // Controls overlay the continuous banner gradient instead of painting a separate bar.
            line(c,32,666,w-32,666,0x5578d9f1,1);
            center(c,"← →  Escolher console     ↑ ↓  Escolher jogos     A  Jogar     X  Detalhes",w/2,698,16,white,normal);
        }
        void drawConsoleHeader(Canvas c){
            final float iconSize=65f, iconGap=12f, arrowGap=44f;
            final float pos=Math.max(0f,Math.min(platformCount-1,platformPosition));
            final int low=(int)Math.floor(pos), high=(int)Math.ceil(pos);
            final int first=Math.max(0,low-1), last=Math.min(platformCount-1,high+1);
            final int count=last-first+1;
            float[] widths=new float[count], lefts=new float[count], weights=new float[count];
            String[] names=new String[count];
            float cursor=0f;
            // Expand only the selected name; measure it before laying out the neighboring icons.
            textPaintFor(21f);
            for(int i=0;i<count;i++){
                int sys=first+i;
                float weight=Math.max(0f,1f-Math.abs(sys-pos));
                weights[i]=weight;
                names[i]=TextUtils.ellipsize(SHORT[sys],textPaint,Math.min(170f,w*.17f),TextUtils.TruncateAt.END).toString();
                widths[i]=iconSize+(iconGap+textPaint.measureText(names[i]))*weight;
                lefts[i]=cursor;
                cursor+=widths[i]+arrowGap;
            }
            float fraction=pos-low;
            int a=low-first,b=high-first;
            float centerA=lefts[a]+widths[a]/2f,centerB=lefts[b]+widths[b]/2f;
            float origin=w*.56f-(centerA+(centerB-centerA)*fraction);
            // A single continuous coordinate system keeps the arrows between the blocks.
            for(int i=0;i<count;i++){
                int sys=first+i;float left=origin+lefts[i],weight=weights[i];
                float distance=Math.abs(sys-pos);
                float opacity=(.30f+.70f*weight)*Math.max(0f,Math.min(1f,2f-distance));
                if(opacity>.001f)consoleIcon(c,sys,left+iconSize/2f,40,iconSize,alpha(white,opacity));
                float nameSpace=widths[i]-iconSize;
                if(weight>.001f&&nameSpace>iconGap){
                    int save=c.save();
                    c.clipRect(left+iconSize,8,left+widths[i],76);
                    label(c,names[i],left+iconSize+iconGap*weight,47,21,alpha(white,weight),medium,0);
                    c.restoreToCount(save);
                }
                if(i==count-1)continue;
                float arrowX=left+widths[i]+arrowGap/2f;
                float rightOpacity=weights[i],leftOpacity=weights[i+1];
                if(rightOpacity>.001f){
                    line(c,arrowX-4,33,arrowX+3,40,alpha(muted,rightOpacity),2.5f);
                    line(c,arrowX+3,40,arrowX-4,47,alpha(muted,rightOpacity),2.5f);
                }
                if(leftOpacity>.001f){
                    line(c,arrowX+4,33,arrowX-3,40,alpha(muted,leftOpacity),2.5f);
                    line(c,arrowX-3,40,arrowX+4,47,alpha(muted,leftOpacity),2.5f);
                }
                if(sys==platform-1||sys==platform){
                    hits.add(new Hit(new RectF(arrowX-arrowGap/2f,12,arrowX+arrowGap/2f,80),sys==platform-1?-5:-6));
                }
            }
        }

        void drawDetails(Canvas c){
            Game g=detailGame;if(g==null)return;
            Bitmap banner=getPanelArt(g,"banner");if(banner!=null)bitmap(c,banner,new RectF(0,0,w,720),true);
            paint.setShader(new LinearGradient(0,0,w,0,new int[]{0xef000000,0xcd000000,0x35000000},new float[]{0,.48f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w,720,paint);paint.setShader(null);
            int saved=c.saveLayerAlpha(0,0,w,720,(int)(255*detailFade));
            label(c,"‹   BIBLIOTECA   /   DETALHES",45,62,20,ice,medium,0);
            Bitmap art=getCover(g);RectF artRect=new RectF(55,100,255,215);if(art!=null)bitmap(c,art,artRect,false);else consoleIcon(c,g.system,150,155,96,white);
            Bitmap titleArt=getPanelArt(g,"title");if(titleArt!=null)bitmap(c,titleArt,new RectF(55,222,Math.min(w*.52f,620),282),false);else label(c,g.name,55,272,38,white,medium,w*.78f);label(c,NAMES[g.system],56,306,18,ice,normal,w*.65f);
            label(c,g.filename,56,342,15,muted,normal,w*.68f);
            String[] items={"Jogar",(preview!=null||previewLoading)?"Parar áudio":"Ouvir apresentação","Personalizar imagem","Voltar"};
            for(int i=0;i<4;i++){float y=369+i*55;RectF r=new RectF(50,y,Math.min(w*.53f,580),y+47);if(detailFocus==i){round(c,r,7,0x4440b9de);line(c,50,y+6,50,y+41,ice,3);}label(c,items[i],67,y+31,23,detailFocus==i?white:muted,medium,r.width()-30);hits.add(new Hit(r,-100-i));}
            label(c,previewStatus,55,624,16,muted,normal,w*.65f);label(c,"↑ ↓  Navegar     A  Selecionar     B  Voltar",55,680,16,white,normal,w*.8f);
            c.restoreToCount(saved);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            float x=e.getX()/scale,y=e.getY()/scale;
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){downX=x;downY=y;downTime=android.os.SystemClock.uptimeMillis();draggingList=false;return true;}
            if(e.getActionMasked()==MotionEvent.ACTION_MOVE){
                if(detailGame!=null)return true;
                float dx=x-downX,dy=y-downY;float axis=layoutMode==2?dx:dy;float cross=layoutMode==2?dy:dx;
                boolean allowed=layoutMode==1?downY>=listTop&&downY<=listBottom:layoutMode==2?downX>w*.16f&&downY>85&&downY<660:downY>80&&downY<666;
                if(platformCount>0&&!draggingList&&allowed&&!library.get(platform).isEmpty()&&Math.abs(axis)>12&&Math.abs(axis)>Math.abs(cross)*1.15f){
                    cancelListAnimation();dragStartPosition=scrollPosition;draggingList=true;
                }
                if(draggingList)dragList(axis);
                return true;
            }
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){if(draggingList)animateList();return true;}
            if(e.getActionMasked()==MotionEvent.ACTION_UP){
                if(detailGame!=null){for(Hit h:hits)if(h.rect.contains(x,y)&&h.action<=-100){detailAction(-h.action-100);performClick();return true;}return true;}
                float dx=x-downX,dy=y-downY;
                if(draggingList){float axis=layoutMode==2?dx:dy;dragList(axis);if(layoutMode!=1&&Math.abs(axis)>60&&selected[platform]==Math.round(dragStartPosition)){int n=library.get(platform).size();int next=Math.max(0,Math.min(n-1,Math.round(dragStartPosition)+(axis<0?1:-1)));if(next!=selected[platform]){selected[platform]=next;sound(0);}}animateList();return true;}
                if(Math.max(Math.abs(dx),Math.abs(dy))>45){
                    if(layoutMode==2){if(Math.abs(dx)>Math.abs(dy))move(dx<0?1:-1);else selectPlatform(platform+(dy<0?1:-1));}else if(Math.abs(dx)>Math.abs(dy))selectPlatform(platform+(dx<0?1:-1));else move(layoutMode==3?(dy<0?1:-1):(dy<0?Math.max(1,Math.min(5,Math.round(-dy/100))):-Math.max(1,Math.min(5,Math.round(dy/100)))));return true;
                }
                for(int hi=hits.size()-1;hi>=0;hi--){Hit h=hits.get(hi);if(!h.rect.contains(x,y))continue;
                    if(h.action==-7){showSettings(0);}else if(h.action==-1)options();else if(h.action==-2)chooseFolder(platform);else if(h.action==-3)openDetails();else if(h.action==-4)launch();else if(h.action==-5)selectPlatform(platform-1);else if(h.action==-6)selectPlatform(platform+1);else if(h.action<=-10)selectPlatform(-h.action-10);
                    else if(h.action>=0){boolean longPress=android.os.SystemClock.uptimeMillis()-downTime>500;int old=selected[platform];if(h.action!=old){selected[platform]=h.action;sound(0);animateList();}if(longPress)openDetails();else if(h.action==old&&h.action==focusIndex())launch();}
                    performClick();return true;
                }
                return true;
            }
            return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
    static final class TextPaintCompat extends android.text.TextPaint {TextPaintCompat(){super(Paint.ANTI_ALIAS_FLAG);}}
}

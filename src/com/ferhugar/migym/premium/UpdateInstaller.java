package com.ferhugar.migym.premium;
import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class UpdateInstaller {
    static final String APK_NAME="mi-gym-update.apk";
    private static final long MAX_BYTES=50L*1024L*1024L;
    static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
    static File downloadVerified(Context c,UpdateChecker.Release r,AtomicBoolean cancelled) throws Exception {
        if(r.code<=UpdateChecker.installedVersion(c)||r.sha256==null||!r.sha256.matches("[0-9a-f]{64}"))
            throw new SecurityException("Missing or invalid update checksum");
        String expected=UpdateChecker.BASE+"Mi-Gym-Premium-Android-"+r.version+".apk";
        if(!expected.equals(r.url))throw new SecurityException("Unexpected source");
        File target=new File(c.getCacheDir(),APK_NAME),part=new File(c.getCacheDir(),"mi-gym-partial.apk");
        if(part.exists()&&!part.delete())throw new IOException("Partial update blocked");
        HttpURLConnection conn=(HttpURLConnection)new URL(expected).openConnection();
        conn.setConnectTimeout(12000);conn.setReadTimeout(20000);conn.setUseCaches(false);conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Accept","application/octet-stream");conn.setRequestProperty("Accept-Encoding","identity");
        MessageDigest sha=MessageDigest.getInstance("SHA-256");long total=0;
        try{
            if(conn.getResponseCode()!=200)throw new IOException("Update unavailable");
            long len=conn.getContentLengthLong();if(len>MAX_BYTES)throw new IOException("APK too large");
            try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(part)){
                byte[] buf=new byte[32768];int n;
                while((n=in.read(buf))!=-1){if(cancelled.get())throw new InterruptedIOException("Cancelled");total+=n;if(total>MAX_BYTES)throw new IOException("APK too large");sha.update(buf,0,n);out.write(buf,0,n);}
                out.getFD().sync();
            }
            if(cancelled.get())throw new InterruptedIOException("Cancelled");
            if(total<=0||!MessageDigest.isEqual(hex(sha.digest()).getBytes(java.nio.charset.StandardCharsets.US_ASCII),r.sha256.getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
                throw new SecurityException("Checksum mismatch");
            verifyPackage(c,part,r.code);
            if(cancelled.get())throw new InterruptedIOException("Cancelled");
            if(target.exists()&&!target.delete())throw new IOException("Previous update blocked");
            if(!part.renameTo(target))throw new IOException("Cannot prepare APK");
            return target;
        }finally{conn.disconnect();if(part.exists())part.delete();}
    }
    static void verifyPackage(Context c,File file,int code) throws Exception {
        PackageManager pm=c.getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo installed=pm.getPackageInfo(c.getPackageName(),flags);
        PackageInfo incoming=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
        if(incoming==null||!c.getPackageName().equals(incoming.packageName))throw new SecurityException("Wrong APK package");
        long iv=Build.VERSION.SDK_INT>=28?incoming.getLongVersionCode():incoming.versionCode;
        if(iv!=code||iv<=UpdateChecker.installedVersion(c))throw new SecurityException("Wrong APK version");
        Signature[] a=Build.VERSION.SDK_INT>=28?(installed.signingInfo==null?null:installed.signingInfo.getApkContentsSigners()):installed.signatures;
        Signature[] b=Build.VERSION.SDK_INT>=28?(incoming.signingInfo==null?null:incoming.signingInfo.getApkContentsSigners()):incoming.signatures;
        if(a==null||b==null||a.length==0||!new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b))))throw new SecurityException("APK signer mismatch");
    }
}

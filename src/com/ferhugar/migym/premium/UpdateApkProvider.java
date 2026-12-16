package com.ferhugar.migym.premium;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public final class UpdateApkProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    private File apk(Uri uri) throws FileNotFoundException{
        if(uri==null||!"/update.apk".equals(uri.getPath())||!((getContext().getPackageName()+".update").equals(uri.getAuthority())))throw new FileNotFoundException("Invalid update URI");
        File f=new File(getContext().getCacheDir(),UpdateInstaller.APK_NAME);if(!f.isFile())throw new FileNotFoundException("No verified update");return f;
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException{
        if(!"r".equals(mode))throw new FileNotFoundException("Read only");
        return ParcelFileDescriptor.open(apk(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri uri){return "application/vnd.android.package-archive";}
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){
        File f;try{f=apk(uri);}catch(FileNotFoundException e){return null;}
        String[] cols=projection!=null?projection:new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        Object[] values=new Object[cols.length];
        for(int i=0;i<cols.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))values[i]="Mi-Gym-Actualizacion.apk";else if(OpenableColumns.SIZE.equals(cols[i]))values[i]=f.length();}
        MatrixCursor c=new MatrixCursor(cols,1);c.addRow(values);return c;
    }
    @Override public Uri insert(Uri uri,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues v,String s,String[] args){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String s,String[] args){throw new UnsupportedOperationException();}
}

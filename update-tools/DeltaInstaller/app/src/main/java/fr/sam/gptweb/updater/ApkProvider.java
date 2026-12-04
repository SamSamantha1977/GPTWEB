package fr.sam.gptweb.updater;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.provider.OpenableColumns;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

public final class ApkProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri uri){return "application/vnd.android.package-archive";}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)
            throws FileNotFoundException {
        if(!"install.apk".equals(uri.getLastPathSegment())||!"r".equals(mode))
            throw new FileNotFoundException("Accès refusé");
        File apk=new File(getContext().getExternalFilesDir("updates"),"install.apk");
        if(!apk.isFile())throw new FileNotFoundException("APK absent");
        return ParcelFileDescriptor.open(apk,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){
        if(!"install.apk".equals(uri.getLastPathSegment()))return null;
        File apk=new File(getContext().getExternalFilesDir("updates"),"install.apk");
        if(!apk.isFile())return null;
        String[] columns=projection==null ?
            new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor cursor=new MatrixCursor(columns);
        Object[] values=new Object[columns.length];
        for(int i=0;i<columns.length;i++){
            if(OpenableColumns.DISPLAY_NAME.equals(columns[i]))values[i]="GPTWEB-v0.4.10.apk";
            else if(OpenableColumns.SIZE.equals(columns[i]))values[i]=apk.length();
        }
        cursor.addRow(values);
        return cursor;
    }
    @Override public Uri insert(Uri uri,ContentValues value){return null;}
    @Override public int update(Uri uri,ContentValues value,String where,String[] args){return 0;}
    @Override public int delete(Uri uri,String where,String[] args){return 0;}
}

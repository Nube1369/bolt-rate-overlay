package com.nube1369.boltrate;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Lightweight zero-dependency ContentProvider to share downloaded update APKs
 * with Android's PackageInstaller.
 */
public class ApkFileProvider extends ContentProvider {

    public static final String AUTHORITY = "com.nube1369.boltrate.apkprovider";
    public static final String UPDATE_FILENAME = "bolt-rate-update.apk";

    public static Uri getUpdateApkUri() {
        return Uri.parse("content://" + AUTHORITY + "/" + UPDATE_FILENAME);
    }

    public static File getUpdateApkFile(Context context) {
        File dir = new File(context.getApplicationContext().getCacheDir(), "updates");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, UPDATE_FILENAME);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        Context ctx = getContext();
        if (ctx == null) throw new FileNotFoundException("No context");
        File file = getUpdateApkFile(ctx);
        if (!file.exists()) {
            throw new FileNotFoundException("Update APK not found");
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}

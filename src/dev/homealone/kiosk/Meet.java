package dev.homealone.kiosk;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;

/**
 * Starts video calls in the Google Meet app. Meet can't run inside our own window, because Amazon's
 * WebView has no WebRTC. Google documents no way to start a call from another app, so this tries the
 * two routes known to have worked and otherwise opens Meet itself.
 */
final class Meet {
    static final String PACKAGE = "com.google.android.apps.tachyon";
    enum Result { CALLING, OPENED, NOT_INSTALLED }

    static boolean installed(Context c, String pkg) {
        try { c.getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    static Result call(Context c, String address) {
        if (!installed(c, PACKAGE)) return Result.NOT_INSTALLED;
        // 1. The "Meet video call" entry that Meet adds to a contact in the address book.
        if (c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            Intent viaContact = contactEntry(c, address);
            if (viaContact != null && open(c, viaContact)) return Result.CALLING;
        }
        // 2. The call intent Meet inherited from Duo. Phone numbers only.
        if (isPhone(address) && open(c, new Intent(PACKAGE + ".action.CALL", Uri.fromParts("tel", digits(address), null))))
            return Result.CALLING;
        // 3. Meet's own screen, to pick the person there.
        Intent home = c.getPackageManager().getLaunchIntentForPackage(PACKAGE);
        return home != null && open(c, home) ? Result.OPENED : Result.NOT_INSTALLED;
    }

    private static Intent contactEntry(Context c, String address) {
        Uri lookup = isPhone(address)
            ? Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(digits(address)))
            : Uri.withAppendedPath(ContactsContract.CommonDataKinds.Email.CONTENT_LOOKUP_URI, Uri.encode(address));
        String idColumn = isPhone(address) ? ContactsContract.PhoneLookup._ID : ContactsContract.Data.CONTACT_ID;
        try (Cursor people = c.getContentResolver().query(lookup, new String[] {idColumn}, null, null, null)) {
            while (people != null && people.moveToNext()) {
                try (Cursor rows = c.getContentResolver().query(ContactsContract.Data.CONTENT_URI,
                        new String[] {ContactsContract.Data._ID, ContactsContract.Data.MIMETYPE},
                        ContactsContract.Data.CONTACT_ID + "=? AND " + ContactsContract.Data.MIMETYPE + " LIKE ?",
                        new String[] {people.getString(0), "vnd.android.cursor.item/" + PACKAGE + "%"}, null)) {
                    while (rows != null && rows.moveToNext()) {
                        if (rows.getString(1).contains("audio")) continue;
                        return new Intent(Intent.ACTION_VIEW).setDataAndType(
                            ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, rows.getLong(0)), rows.getString(1));
                    }
                }
            }
        } catch (RuntimeException e) {
            return null; // no usable address book on this tablet
        }
        return null;
    }

    private static boolean open(Context c, Intent i) {
        try {
            c.startActivity(i.setPackage(PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    static boolean isPhone(String a) { return a.matches("\\+?[0-9 ()./-]{7,24}"); }
    static boolean isEmail(String a) { return a.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"); }
    static String digits(String a) { return a.replaceAll("[^+0-9]", ""); }
}

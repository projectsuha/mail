package com.suha.muzik;

import android.content.Context;
import android.database.Cursor;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

/** SD kart / dahili hafızadaki müzik dosyalarını MediaStore ile tarar. */
public class SongStore {

    public static List<Song> tara(Context c) {
        List<Song> list = new ArrayList<>();
        String[] proj = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DURATION
        };
        String sel = MediaStore.Audio.Media.IS_MUSIC + "!=0";
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, sel, null,
                    MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC");
            if (cur != null) {
                int iId = cur.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                int iAlb = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
                int iT = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                int iAr = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
                int iAl = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
                int iD = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA);
                int iDur = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                while (cur.moveToNext()) {
                    list.add(new Song(
                            cur.getLong(iId), cur.getLong(iAlb), cur.getString(iT), cur.getString(iAr),
                            cur.getString(iAl), cur.getString(iD), cur.getLong(iDur)));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        return list;
    }
}

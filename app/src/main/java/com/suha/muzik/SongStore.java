package com.suha.muzik;

import android.content.Context;
import android.database.Cursor;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

/** SD kart / dahili hafızadaki müzik dosyalarını MediaStore ile tarar. */
public class SongStore {

    /** Verilen kimliklerdeki şarkıları, istenen sırayla döndürür (son oturumu geri yüklemek için). */
    public static List<Song> idIle(Context c, List<Long> ids) {
        List<Song> r = new ArrayList<>();
        if (ids == null || ids.isEmpty()) return r;
        java.util.Map<Long, Song> m = new java.util.HashMap<>();
        for (Song s : tara(c)) m.put(s.id, s);
        for (Long id : ids) { Song s = m.get(id); if (s != null) r.add(s); }
        return r;
    }

    public static List<Song> tara(Context c) {
        List<Song> list = new ArrayList<>();
        String[] proj = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATE_ADDED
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
                int iAdd = cur.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED);
                while (cur.moveToNext()) {
                    list.add(new Song(
                            cur.getLong(iId), cur.getLong(iAlb), cur.getString(iT), cur.getString(iAr),
                            cur.getString(iAl), cur.getString(iD), cur.getLong(iDur), cur.getLong(iAdd)));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        return list;
    }
}

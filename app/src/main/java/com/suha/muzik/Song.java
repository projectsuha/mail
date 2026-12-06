package com.suha.muzik;

import android.content.ContentUris;
import android.net.Uri;
import android.provider.MediaStore;

/** Tek şarkı — MediaStore'dan okunur. */
public class Song {
    public final long id;
    public final long albumId;
    public final String title, artist, album, data;
    public final long duration;
    public final long added; // MediaStore DATE_ADDED (saniye)

    public Song(long id, long albumId, String title, String artist, String album, String data, long duration, long added) {
        this.id = id;
        this.albumId = albumId;
        this.title = title != null ? title : "Adsız";
        this.artist = artist;
        this.album = album;
        this.data = data;
        this.duration = duration;
        this.added = added;
    }

    public Uri uri() {
        return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
    }

    @Override
    public String toString() {
        return title + (artist != null && !artist.isEmpty() && !"<unknown>".equals(artist) ? "   ·   " + artist : "");
    }
}

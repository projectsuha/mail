package com.suha.muzik;

import java.util.ArrayList;
import java.util.List;

/** Kütüphane grubu: albüm / sanatçı / klasör. Kapak için bir albumId taşır. */
public class Grup {
    public final String ad;      // görünen ad (albüm/sanatçı/klasör adı)
    public String alt;           // alt satır (sanatçı ya da "N şarkı")
    public final long albumId;   // kapak için
    public final List<Song> sarkilar;

    public Grup(String ad, String alt, long albumId) {
        this.ad = ad != null ? ad : "Bilinmeyen";
        this.alt = alt;
        this.albumId = albumId;
        this.sarkilar = new ArrayList<>();
    }
}

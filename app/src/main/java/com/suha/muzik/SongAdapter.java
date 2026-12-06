package com.suha.muzik;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.SectionIndexer;
import android.widget.TextView;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Şarkı listesi: kapak + ad + sanatçı. Kapak arka planda yüklenir; A-Z hızlı kaydırma (SectionIndexer). */
public class SongAdapter extends ArrayAdapter<Song> implements SectionIndexer {

    private final LayoutInflater inf;
    private final int px;
    private final Bitmap ph;
    private final int renkNormal, renkAkt;
    private long calanId = -1;

    private String[] bolumAd;
    private Integer[] bolumPos;

    public SongAdapter(Context c, List<Song> songs) {
        super(c, 0, songs);
        inf = LayoutInflater.from(c);
        px = Math.round(56 * c.getResources().getDisplayMetrics().density);
        ph = AlbumArt.placeholder(c);
        renkNormal = c.getResources().getColor(R.color.wk_text);
        renkAkt = c.getResources().getColor(R.color.wk_accent);
        indexKur();
    }

    private void indexKur() {
        List<String> ad = new ArrayList<>();
        List<Integer> pos = new ArrayList<>();
        String son = null;
        for (int i = 0; i < getCount(); i++) {
            Song s = getItem(i);
            String h = harf(s == null ? "" : s.title);
            if (!h.equals(son)) { ad.add(h); pos.add(i); son = h; }
        }
        bolumAd = ad.toArray(new String[0]);
        bolumPos = pos.toArray(new Integer[0]);
    }

    private String harf(String t) {
        if (t == null || t.isEmpty()) return "#";
        char c = Character.toUpperCase(t.charAt(0));
        return Character.isLetter(c) ? String.valueOf(c) : "#";
    }

    @Override public Object[] getSections() { return bolumAd != null ? bolumAd : new String[0]; }

    @Override public int getPositionForSection(int i) {
        if (bolumPos == null || bolumPos.length == 0) return 0;
        if (i < 0) i = 0;
        if (i >= bolumPos.length) i = bolumPos.length - 1;
        return bolumPos[i];
    }

    @Override public int getSectionForPosition(int pos) {
        if (bolumPos == null) return 0;
        for (int i = bolumPos.length - 1; i >= 0; i--) if (pos >= bolumPos[i]) return i;
        return 0;
    }

    /** Verilen kimlikteki şarkıyı turuncu vurgular (çalma sırası ekranı). */
    public void setCalan(long id) { calanId = id; notifyDataSetChanged(); }

    static class VH { ImageView cover; TextView title, artist; }

    @NonNull
    @Override
    public View getView(int pos, View convertView, @NonNull ViewGroup parent) {
        VH vh;
        if (convertView == null) {
            convertView = inf.inflate(R.layout.item_song, parent, false);
            vh = new VH();
            vh.cover = convertView.findViewById(R.id.cover);
            vh.title = convertView.findViewById(R.id.title);
            vh.artist = convertView.findViewById(R.id.artist);
            convertView.setTag(vh);
        } else {
            vh = (VH) convertView.getTag();
        }

        final Song s = getItem(pos);
        if (s == null) return convertView;

        vh.title.setText(s.title);
        vh.title.setTextColor(s.id == calanId ? renkAkt : renkNormal);
        String ar = (s.artist == null || s.artist.isEmpty() || "<unknown>".equals(s.artist)) ? "Bilinmeyen sanatçı" : s.artist;
        vh.artist.setText(ar);

        final ImageView iv = vh.cover;
        iv.setTag(s.albumId);
        Bitmap mem = AlbumArt.bellek(s.albumId);
        if (mem != null) {
            iv.setImageBitmap(mem);
        } else {
            iv.setImageBitmap(ph);
            AlbumArt.yukle(getContext(), s.albumId, px, new AlbumArt.Cb() {
                @Override public void geldi(Bitmap b) {
                    Object tag = iv.getTag();
                    if (b != null && tag != null && (Long) tag == s.albumId) iv.setImageBitmap(b);
                }
            });
        }
        return convertView;
    }
}

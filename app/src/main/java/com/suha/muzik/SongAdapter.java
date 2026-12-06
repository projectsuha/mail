package com.suha.muzik;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import java.util.List;

/** Şarkı listesi: kapak + ad + sanatçı. Kapak arka planda yüklenir (AlbumArt). */
public class SongAdapter extends ArrayAdapter<Song> {

    private final LayoutInflater inf;
    private final int px;
    private final Bitmap ph;
    private final int renkNormal, renkAkt;
    private long calanId = -1;

    public SongAdapter(Context c, List<Song> songs) {
        super(c, 0, songs);
        inf = LayoutInflater.from(c);
        px = Math.round(56 * c.getResources().getDisplayMetrics().density);
        ph = AlbumArt.placeholder(c);
        renkNormal = c.getResources().getColor(R.color.wk_text);
        renkAkt = c.getResources().getColor(R.color.wk_accent);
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

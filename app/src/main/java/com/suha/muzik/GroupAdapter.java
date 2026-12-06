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

/** Albüm / sanatçı / klasör listesi — kapak + ad + alt satır. item_song düzenini kullanır. */
public class GroupAdapter extends ArrayAdapter<Grup> {

    private final LayoutInflater inf;
    private final int px;
    private final Bitmap ph;

    public GroupAdapter(Context c, List<Grup> gruplar) {
        super(c, 0, gruplar);
        inf = LayoutInflater.from(c);
        px = Math.round(56 * c.getResources().getDisplayMetrics().density);
        ph = AlbumArt.placeholder(c);
    }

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

        final Grup g = getItem(pos);
        if (g == null) return convertView;

        vh.title.setText(g.ad);
        vh.artist.setText(g.alt);

        final ImageView iv = vh.cover;
        iv.setTag(g.albumId);
        Bitmap mem = AlbumArt.bellek(g.albumId);
        if (mem != null) {
            iv.setImageBitmap(mem);
        } else {
            iv.setImageBitmap(ph);
            AlbumArt.yukle(getContext(), g.albumId, px, new AlbumArt.Cb() {
                @Override public void geldi(Bitmap b) {
                    Object tag = iv.getTag();
                    if (b != null && tag != null && (Long) tag == g.albumId) iv.setImageBitmap(b);
                }
            });
        }
        return convertView;
    }
}

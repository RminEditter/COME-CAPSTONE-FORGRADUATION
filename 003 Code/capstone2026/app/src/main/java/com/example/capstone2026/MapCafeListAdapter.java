package com.example.capstone2026;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.*;

final class MapCafeListAdapter extends RecyclerView.Adapter<MapCafeListAdapter.Holder> {
    interface Listener { void select(CafeMapItem cafe); void detail(CafeMapItem cafe); }
    private final Listener listener;
    private List<CafeMapItem> cafes = new ArrayList<>();
    private Map<String,CafeRatingStats> ratings = new HashMap<>();
    private String selected;
    private double lat, lng;
    private String ratingState = "평가 불러오는 중";
    MapCafeListAdapter(Listener listener) { this.listener = listener; }
    void submit(List<CafeMapItem> cafes, double lat, double lng, String selected) {
        this.cafes = new ArrayList<>(cafes); this.lat=lat; this.lng=lng; this.selected=selected; notifyDataSetChanged();
    }
    void ratings(Map<String,CafeRatingStats> ratings, boolean success) {
        this.ratings=ratings; ratingState=success ? "평가 없음" : "평가 조회 실패"; notifyDataSetChanged();
    }
    int select(String id) {
        String old=selected; selected=id; int position=-1;
        for(int i=0;i<cafes.size();i++) {
            if(cafes.get(i).id.equals(old) || cafes.get(i).id.equals(id)) notifyItemChanged(i);
            if(cafes.get(i).id.equals(id)) position=i;
        }
        return position;
    }
    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_map_cafe,parent,false));
    }
    @Override public void onBindViewHolder(@NonNull Holder h,int position) {
        CafeMapItem cafe=cafes.get(position); boolean active=cafe.id.equals(selected);
        h.itemView.setSelected(active); h.itemView.setBackgroundColor(active ? 0xFFF2E4D7 : 0xFFFFFFFF);
        h.name.setText((active ? "선택 · " : "") + cafe.name);
        double meters=MapSearchResults.distance(lat,lng,cafe.latitude,cafe.longitude);
        String distance=meters>=1000 ? String.format(Locale.KOREA,"%.1fkm",meters/1000) : Math.round(meters)+"m";
        CafeRatingStats stats=ratings.get(cafe.id);
        h.meta.setText(distance+" · "+(stats==null || stats.visitCount==0 ? ratingState
                : String.format(Locale.KOREA,"★ %.1f · 평가 %d개",stats.avgRating,stats.visitCount)));
        h.tags.setText(cafe.tags.isEmpty() ? "등록된 태그 없음" : cafe.tags.trim());
        h.address.setText(cafe.address);
        h.itemView.setOnClickListener(v->listener.select(cafe));
        h.detail.setOnClickListener(v->listener.detail(cafe));
        h.detail.setContentDescription(cafe.name+" 상세 보기");
    }
    @Override public int getItemCount(){return cafes.size();}
    static class Holder extends RecyclerView.ViewHolder {
        TextView name,meta,tags,address; Button detail;
        Holder(View v){super(v);name=v.findViewById(R.id.mapRowName);meta=v.findViewById(R.id.mapRowMeta);
            tags=v.findViewById(R.id.mapRowTags);address=v.findViewById(R.id.mapRowAddress);detail=v.findViewById(R.id.mapRowDetail);}
    }
}

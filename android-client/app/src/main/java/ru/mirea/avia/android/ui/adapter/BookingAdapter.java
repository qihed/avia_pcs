package ru.mirea.avia.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.AnalyticsFormatter;
import ru.mirea.avia.android.util.BookingFormatter;

public final class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.Holder> {
    private final List<ApiModels.Booking> items=new ArrayList<>();
    private Consumer<ApiModels.Booking> onClick=x->{};
    public void setOnClick(Consumer<ApiModels.Booking> consumer){onClick=consumer;}
    public void submit(List<ApiModels.Booking> list){items.clear();if(list!=null)items.addAll(list);notifyDataSetChanged();}
    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type){
        View row=LayoutInflater.from(parent.getContext()).inflate(ru.mirea.avia.android.R.layout.item_booking,parent,false);
        return new Holder(row);
    }
    @Override public void onBindViewHolder(@NonNull Holder h,int position){
        ApiModels.Booking b=items.get(position);
        String passenger=b.passenger==null?"—":b.passenger.fullName();
        h.a.setText((b.bookingCode==null?"Бронь":b.bookingCode)+"  ·  "+AnalyticsFormatter.status(b.status));
        String flight=b.flight==null?"Рейс неизвестен":BookingFormatter.flight(b.flight.flightNumber,b.flight.departureAirport,b.flight.arrivalAirport);
        h.b.setText(passenger+" · "+flight+" · "+AnalyticsFormatter.money(b.price));
        h.itemView.setOnClickListener(v->onClick.accept(b));
    }
    @Override public int getItemCount(){return items.size();}
    static final class Holder extends RecyclerView.ViewHolder {
        final TextView a,b;
        Holder(View v){super(v);a=v.findViewById(android.R.id.text1);b=v.findViewById(android.R.id.text2);}
    }
}

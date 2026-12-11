package ru.mirea.avia.android.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.ui.adapter.BookingAdapter;

/** Рабочий read-only список, поиск, серверная пагинация и pull-to-refresh. */
public final class BookingsActivity extends SecureActivity {
    private static final int SIZE=20;
    private int page=0, pages=0;
    private String q="";
    private boolean archived=false, loading=false;
    private BookingAdapter adapter;
    private SwipeRefreshLayout refresh;
    private TextView count;
    private View previous, next;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_bookings);
        findViewById(R.id.backButton).setOnClickListener(v->finish());
        count=findViewById(R.id.pageInfo);
        previous=findViewById(R.id.previousButton);
        next=findViewById(R.id.nextButton);
        RecyclerView list=findViewById(R.id.bookingList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter=new BookingAdapter(); list.setAdapter(adapter);
        adapter.setOnClick(item-> message("Карточка " + item.bookingCode + " — точка расширения для команды"));
        refresh=findViewById(R.id.refresh);
        refresh.setOnRefreshListener(()->load());
        previous.setOnClickListener(v->{ if(!loading && page>0){page--;load();} });
        next.setOnClickListener(v->{ if(!loading && page+1<pages){page++;load();} });
        EditText search=findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                search.removeCallbacks(searchJob);
                q=s.toString().trim();page=0;search.postDelayed(searchJob,450);
            }
            public void afterTextChanged(Editable e){}
        });
        findViewById(R.id.archiveToggle).setOnClickListener(v->{
            archived=!archived; page=0;
            ((android.widget.Button)v).setText(archived?"Архив: показать активные":"Активные: показать архив");
            load();
        });
        load();
    }
    private final Runnable searchJob=this::load;
    private void load() {
        if(loading) return;
        loading=true;refresh.setRefreshing(true);
        enqueue(api().secureApi().bookings(q.isEmpty()?null:q,archived,page,SIZE), response->{
            loading=false;refresh.setRefreshing(false);
            if(response==null){count.setText("Нет данных");return;}
            pages=response.totalPages;
            adapter.submit(response.content);
            count.setText("Стр. " +(page+1)+" из "+Math.max(1,pages)+" · всего "+response.totalElements);
            previous.setEnabled(page>0);next.setEnabled(page+1<pages);
        },failure->{loading=false;refresh.setRefreshing(false);errorDialog("Не удалось загрузить бронирования",failure);});
    }
}

package ru.mirea.avia.android.ui;

import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.Nullable;
import com.google.android.material.card.MaterialCardView;
import java.util.List;
import ru.mirea.avia.android.R;
import ru.mirea.avia.android.model.ApiModels;
import ru.mirea.avia.android.util.AnalyticsFormatter;

/** Реальный Android-дашборд на данных GET /api/analytics + /api/analytics/mobile. */
public final class DashboardActivity extends SecureActivity {
    private LinearLayout content;
    private ProgressBar loading;
    private ApiModels.Analytics base;
    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if(!requireSession())return;
        setContentView(R.layout.activity_dashboard);
        findViewById(R.id.backButton).setOnClickListener(v->finish());
        findViewById(R.id.reloadButton).setOnClickListener(v->load());
        content=findViewById(R.id.dashboardContent);
        loading=findViewById(R.id.dashboardProgress);
        load();
    }
    private void load(){
        findViewById(R.id.reloadButton).setEnabled(false);
        loading.setVisibility(View.VISIBLE);content.removeAllViews();
        enqueue(api().secureApi().analytics(),result->{
            loading.setVisibility(View.GONE);
            if(result==null){findViewById(R.id.reloadButton).setEnabled(true);addText("Нет данных аналитики",20,true);return;}
            base=result;renderBase(result);
            loadExtra();
        },fail->{findViewById(R.id.reloadButton).setEnabled(true);loading.setVisibility(View.GONE);errorDialog("Ошибка загрузки статистики",fail);});
    }
    private void loadExtra(){
        enqueue(api().secureApi().mobileAnalytics(),data->{
            findViewById(R.id.reloadButton).setEnabled(true);
            if(data!=null)renderExtra(data);
        },fail->{
            findViewById(R.id.reloadButton).setEnabled(true);
            addText("Дополнительные показатели недоступны. "
                    + "Добавьте MobileAnalyticsController в backend (инструкция в README).",13,false);
        });
    }
    private void renderBase(ApiModels.Analytics a){
        title("Обзор авиабронирований");
        metric("Всего бронирований",String.valueOf(a.totalBookings));
        pair("Активные",String.valueOf(a.activeBookings),"Архив",String.valueOf(a.archivedBookings));
        pair("Пассажиры",String.valueOf(a.totalPassengers),"Рейсы",String.valueOf(a.totalFlights));
        metric("Выручка по оплаченным/завершённым",AnalyticsFormatter.money(a.revenue));
        section("Бронирования по статусам",a.bookingsByStatus,a.totalBookings,0);
        section("По классам обслуживания",a.bookingsByFareClass,a.totalBookings,1);
    }
    private void renderExtra(ApiModels.MobileAnalytics a){
        title("Дополнительные показатели КР №4");
        metric("Средняя цена бронирования",AnalyticsFormatter.money(a.averagePrice));
        metric("С дополнительным багажом",String.valueOf(a.extraBaggageBookings));
        section("По рейсам",a.bookingsByFlight,base==null?0:base.totalBookings,3);
        section("По срочности вылета",a.bookingsByUrgency,base==null?0:base.totalBookings,2);
    }
    private void title(String value){ addText(value,21,true); }
    private void metric(String label,String value){
        content.addView(metricCard(label,value));
    }
    private void pair(String a,String av,String b,String bv){
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        for(MaterialCardView card:new MaterialCardView[]{metricCard(a,av),metricCard(b,bv)}){
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.setMargins(dp(4),dp(4),dp(4),dp(8));row.addView(card,lp);
        }
        content.addView(row);
    }
    private MaterialCardView metricCard(String label,String value){
        MaterialCardView card=card();
        LinearLayout inner=new LinearLayout(this);inner.setOrientation(LinearLayout.VERTICAL);inner.setPadding(dp(18),dp(15),dp(18),dp(15));
        TextView name=text(label,13,false); name.setTextColor(Color.rgb(85,104,126)); inner.addView(name);
        TextView number=text(value,26,true);number.setPadding(0,dp(6),0,0);inner.addView(number);
        card.addView(inner);return card;
    }
    private void section(String heading,List<ApiModels.NamedCount> values,long total,int kind){
        addText(heading,18,true);
        if(values==null||values.isEmpty()){addText("Нет записей",13,false);return;}
        MaterialCardView card=card();
        LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(16),dp(14),dp(16),dp(14));
        for(ApiModels.NamedCount item:values){
            if(item==null)continue;
            String name=item.name;
            if(kind==0)name=AnalyticsFormatter.status(name);
            else if(kind==1)name=AnalyticsFormatter.fare(name);
            else if(kind==2)name=AnalyticsFormatter.urgency(name);
            TextView label=text(name+" · "+item.count,14,false);
            list.addView(label);
            ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.secondary)));
            bar.setMax(100);bar.setProgress(AnalyticsFormatter.percent(item.count,total));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(8));lp.setMargins(0,dp(6),0,dp(15));
            list.addView(bar,lp);
        }
        card.addView(list);content.addView(card);
    }
    private MaterialCardView card(){
        MaterialCardView card=new MaterialCardView(this);
        card.setRadius(dp(18));card.setCardElevation(0);card.setStrokeWidth(dp(1));card.setStrokeColor(getColor(R.color.outline));card.setCardBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(6),0,dp(10));card.setLayoutParams(lp);
        return card;
    }
    private void addText(String value,int sp,boolean bold){
        TextView view=text(value,sp,bold);
        view.setPadding(0,dp(12),0,dp(8));content.addView(view);
    }
    private TextView text(String value,int sp,boolean bold){
        TextView view=new TextView(this);view.setText(value);view.setTextSize(sp);
        view.setTextColor(Color.rgb(22,52,95));
        if(bold)view.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return view;
    }
    private int dp(int value){return (int)(getResources().getDisplayMetrics().density*value+0.5f);}
}

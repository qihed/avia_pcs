package ru.mirea.avia.android.ui;
import android.os.Bundle;
import android.widget.TextView;
import androidx.annotation.Nullable;
import ru.mirea.avia.android.R;
/** Явный каркас для разделов других разработчиков, без фальшивых рабочих функций. */
public final class ModuleActivity extends SecureActivity {
    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_module);
        String title=getIntent().getStringExtra("title");
        ((TextView)findViewById(R.id.moduleTitle)).setText(title==null?"Раздел":title);
        ((TextView)findViewById(R.id.moduleMessage)).setText(
                "Экран-подготовка для командной разработки.\n"
                + "REST-методы для соответствующих функций уже есть в backend. "
                + "Здесь нужно реализовать форму, список и обработку действий по ТЗ.");
        findViewById(R.id.backButton).setOnClickListener(v->finish());
    }
}

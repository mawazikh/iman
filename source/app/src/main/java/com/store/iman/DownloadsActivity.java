package com.store.iman;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;

/** التحميلات: اللي اتحمّل من التلاوات، حجمه، ومسحه. */
public class DownloadsActivity extends BaseActivity {

    private LinearLayout list;
    private LinearLayout adhanList;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            fill();
            handler.postDelayed(this, 1200L);
        }
    };

    @Override
    protected String screenTitle() {
        return "التحميلات";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "المساحة المستخدمة"));
        list = Ui.column(this);
        card.addView(list);
        body.addView(card);

        LinearLayout acard = Ui.card(this);
        acard.addView(Ui.heading(this, "أصوات الأذان على الجهاز"));
        adhanList = Ui.column(this);
        acard.addView(adhanList);
        body.addView(acard);
        fill();
        handler.postDelayed(tick, 1200L);
    }

    private void fill() {
        if (list == null) return;
        list.removeAllViews();
        QuranData data = QuranData.get();
        if (!data.isLoaded()) {
            list.addView(Ui.note(this, "جارٍ التحميل…"));
            return;
        }
        long total = 0;
        boolean any = false;
        for (QuranData.Reciter r : data.reciters()) {
            File dir = QuranDownloads.dirFor(this, r.id);
            if (!dir.exists()) continue;
            long size = QuranDownloads.sizeOnDisk(this, r.id, 0);
            if (size <= 0) continue;
            any = true;
            total += size;
            final QuranData.Reciter rec = r;

            LinearLayout row = Ui.row(this);
            row.setPadding(0, dp(10), 0, dp(10));
            LinearLayout col = Ui.column(this);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(this, r.name, 15f, Ui.TEXT, true));
            col.addView(Ui.text(this, sizeLabel(size), 12f, Ui.MUTED, false));
            row.addView(col);
            TextView del = Ui.text(this, "مسح", 13f, 0xFFB00020, true);
            del.setPadding(dp(10), dp(6), dp(10), dp(6));
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    new AlertDialog.Builder(DownloadsActivity.this)
                            .setTitle("مسح تلاوات " + rec.name + "؟")
                            .setPositiveButton("امسح", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    deleteDir(QuranDownloads.dirFor(DownloadsActivity.this, rec.id));
                                    fill();
                                }
                            })
                            .setNegativeButton("إلغاء", null)
                            .show();
                }
            });
            row.addView(del);
            list.addView(row);
            list.addView(Ui.divider(this));
        }
        if (!any) {
            list.addView(Ui.note(this, "مفيش تلاوات محمّلة. من قايمة القراء اضغط زر التحميل جنب القارئ."));
        } else {
            list.addView(Ui.note(this, "الإجمالي: " + sizeLabel(total)));
        }
        fillAdhan();
    }

    /** أصوات الأذان اللي نزّلها بنفسه: حجم كل واحد ومسحه. المضمّن في الأبلكيشن ما بيتمسحش. */
    private void fillAdhan() {
        if (adhanList == null) return;
        adhanList.removeAllViews();
        long total = 0;
        int n = 0;
        for (final AdhanCatalog.Adhan a : AdhanCatalog.all(this)) {
            if (AdhanCatalog.stateOf(this, a) != 1) continue;
            File f = AdhanCatalog.localFile(this, a.adhanFile);
            if (f == null) continue;
            final long size = f.length();
            total += size;
            n++;

            LinearLayout row = Ui.row(this);
            row.setPadding(0, dp(10), 0, dp(10));
            LinearLayout col = Ui.column(this);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(this, a.muezzin, 15f, Ui.TEXT, true));
            col.addView(Ui.text(this, a.mosque + " — " + sizeLabel(size), 12f, Ui.MUTED, false));
            row.addView(col);
            TextView del = Ui.text(this, "مسح", 13f, 0xFFB00020, true);
            del.setPadding(dp(10), dp(6), dp(10), dp(6));
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    new AlertDialog.Builder(DownloadsActivity.this)
                            .setTitle("مسح صوت " + a.muezzin + "؟")
                            .setMessage("هيتشال من الجهاز ويفضي " + sizeLabel(size) + "، وتقدر تنزّله تاني وقت ما تحب.")
                            .setPositiveButton("امسح", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    File f2 = AdhanCatalog.localFile(DownloadsActivity.this, a.adhanFile);
                                    if (f2 != null) f2.delete();
                                    fill();
                                }
                            })
                            .setNegativeButton("إلغاء", null)
                            .show();
                }
            });
            row.addView(del);
            adhanList.addView(row);
            adhanList.addView(Ui.divider(this));
        }
        if (n == 0) {
            adhanList.addView(Ui.note(this, "مفيش أذان محمّل. الافتراضي جوه الأبلكيشن ومش بيتشال، وأي أذان تنزّله هيبان هنا بحجمه."));
        } else {
            adhanList.addView(Ui.note(this, "إجمالي الأذانات: " + sizeLabel(total)));
        }
    }

    private void deleteDir(File dir) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) f.delete();
        }
        dir.delete();
    }

    private String sizeLabel(long bytes) {
        if (bytes < 1024 * 1024) return Text.num((int) Math.max(1, bytes / 1024)) + " كيلو";
        return Text.num((int) (bytes / (1024 * 1024))) + " ميجا";
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        super.onDestroy();
    }
}

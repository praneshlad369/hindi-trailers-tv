package com.cleantv.trailers;

import android.app.job.*;
import android.content.ComponentName;
import android.content.Context;

/** Checks the feeds every 3 hours: a feed only lists a channel's latest 15 uploads, so busy channels move fast. */
public class SyncJob extends JobService {
    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js.getPendingJob(1) != null) return;
        js.schedule(new JobInfo.Builder(1, new ComponentName(c, SyncJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(3 * 3600000L).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> { Store.sync(getApplicationContext()); jobFinished(p, false); }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return true; }
}

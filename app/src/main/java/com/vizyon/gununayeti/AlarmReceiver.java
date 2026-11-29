package com.vizyon.gununayeti;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Reminder.show(c);
        Reminder.schedule(c);
    }
}

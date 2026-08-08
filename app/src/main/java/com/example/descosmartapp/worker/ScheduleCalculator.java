package com.example.descosmartapp.worker;

import java.util.Calendar;

final class ScheduleCalculator {
    private ScheduleCalculator() {}

    static long nextDelay(Calendar now, int[][] checkTimes) {
        long best = Long.MAX_VALUE;
        for (int[] time : checkTimes) {
            Calendar target = (Calendar) now.clone();
            target.set(Calendar.HOUR_OF_DAY, time[0]);
            target.set(Calendar.MINUTE, time[1]);
            target.set(Calendar.SECOND, 0);
            target.set(Calendar.MILLISECOND, 0);
            if (!target.after(now)) {
                target.add(Calendar.DAY_OF_MONTH, 1);
            }
            best = Math.min(best, target.getTimeInMillis() - now.getTimeInMillis());
        }
        return best;
    }
}

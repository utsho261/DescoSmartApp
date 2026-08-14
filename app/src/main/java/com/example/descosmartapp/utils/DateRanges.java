package com.example.descosmartapp.utils;

import java.util.Calendar;
import java.util.Locale;

public final class DateRanges {
    private DateRanges() {}

    public static String formatDate(Calendar calendar) {
        return String.format(Locale.ENGLISH, "%04d-%02d-%02d", calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH));
    }

    public static String formatMonth(Calendar calendar) {
        return String.format(Locale.ENGLISH, "%04d-%02d", calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1);
    }

    public static RechargeYear rechargeYear(Calendar today) {
        Calendar end = (Calendar) today.clone();
        
        Calendar middle = (Calendar) today.clone();
        middle.add(Calendar.MONTH, -6);
        // Ensure we are at the end of the previous range for 'middle'
        middle.set(Calendar.DAY_OF_MONTH, middle.getActualMaximum(Calendar.DAY_OF_MONTH));
        
        Calendar recentStart = (Calendar) middle.clone();
        recentStart.add(Calendar.DAY_OF_MONTH, 1);
        
        Calendar start = (Calendar) today.clone();
        start.add(Calendar.MONTH, -12);
        // Start from the first day of that month to be safe
        start.set(Calendar.DAY_OF_MONTH, 1);
        
        return new RechargeYear(formatDate(start), formatDate(middle), formatDate(recentStart), formatDate(end));
    }

    public static MonthRange lastTwelveMonths(Calendar today) {
        Calendar start = (Calendar) today.clone();
        start.add(Calendar.MONTH, -11);
        return new MonthRange(formatMonth(start), formatMonth(today));
    }

    public static final class RechargeYear {
        public final String olderFrom;
        public final String olderTo;
        public final String recentFrom;
        public final String recentTo;

        public RechargeYear(String olderFrom, String olderTo, String recentFrom, String recentTo) {
            this.olderFrom = olderFrom;
            this.olderTo = olderTo;
            this.recentFrom = recentFrom;
            this.recentTo = recentTo;
        }
    }

    public static final class MonthRange {
        public final String from;
        public final String to;

        public MonthRange(String from, String to) {
            this.from = from;
            this.to = to;
        }
    }
}

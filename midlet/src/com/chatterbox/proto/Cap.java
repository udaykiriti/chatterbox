package com.chatterbox.proto;

import java.util.Vector;

/**
 * IRCv3 CAP (Client Capabilities) negotiation.
 *
 * Lightweight implementation for the few caps we care about:
 *  - server-time      : attaches @time= tag to messages
 *  - account-track    : ACCOUNT messages for nick account changes
 *  - batch            : labeled message batches (e.g. history replay)
 *  - account-notify   : account in JOIN/PART/QUIT
 *  - extended-join    : account+realname in JOIN
 *  - invite-notify    : INVITE notifications
 *  - chghost          : CHGHOST notifications
 *  - multi-prefix     : show all prefix modes in NAMES
 *
 * Pure CLDC, no deps. The Session will call this during registration.
 */
public final class Cap {

    private Cap() {
    }

    public static final String LS = "LS";
    public static final String LIST = "LIST";
    public static final String REQ = "REQ";
    public static final String ACK = "ACK";
    public static final String NAK = "NAK";
    public static final String END = "END";
    public static final String NEW = "NEW";
    public static final String DEL = "DEL";

    /** Caps we want to request. Add more as needed. */
    private static final String[] DESIRED = {
        "server-time",
        "account-track",
        "batch",
        "account-notify",
        "extended-join",
        "invite-notify",
        "chghost",
        "multi-prefix"
    };

    /** Build CAP REQ line for all desired caps. */
    public static String reqAll() {
        StringBuffer sb = new StringBuffer("CAP REQ :");
        for (int i = 0; i < DESIRED.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(DESIRED[i]);
        }
        return sb.toString() + "\r\n";
    }

    /** Build CAP END to finish negotiation. */
    public static String end() {
        return "CAP END\r\n";
    }

    /** Parse a CAP line from server. Returns the subcommand (ACK, NAK, LIST, etc.). */
    public static String parseSubcommand(IrcLine line) {
        String[] params = line.getParams();
        if (params == null || params.length < 2) {
            return null;
        }
        return params[1].toUpperCase();
    }

    /** Parse acknowledged caps from CAP ACK. */
    public static String[] parseAckCaps(IrcLine line) {
        String[] params = line.getParams();
        if (params == null || params.length < 3) {
            return new String[0];
        }
        // params[2] is the cap list (space-separated, may be trailing)
        String list = params.length > 3 ? params[2] + " " + params[3] : params[2];
        Vector v = com.chatterbox.core.Str.words(list);
        String[] out = new String[v.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = (String) v.elementAt(i);
        }
        return out;
    }

    /** Check if a specific cap was acknowledged. */
    public static boolean isAcked(String[] acked, String cap) {
        if (acked == null) {
            return false;
        }
        for (int i = 0; i < acked.length; i++) {
            if (cap.equals(acked[i])) {
                return true;
            }
        }
        return false;
    }

    /** Extract @time= timestamp from a message tag. Returns millis since epoch or -1. */
    public static long parseServerTime(String tags) {
        if (tags == null || !tags.startsWith("@")) {
            return -1;
        }
        // Format: @time=2024-01-15T12:34:56.789Z;other=val
        String ts = tagValue(tags, "time");
        if (ts == null) {
            return -1;
        }
        return parseIso8601(ts);
    }

    /** Minimal ISO-8601 parser for server-time. Returns millis or -1. */
    private static long parseIso8601(String s) {
        // 2024-01-15T12:34:56.789Z  or  2024-01-15T12:34:56Z
        if (s.length() < 19) {
            return -1;
        }
        try {
            int year = Integer.parseInt(s.substring(0, 4));
            int month = Integer.parseInt(s.substring(5, 7)) - 1;
            int day = Integer.parseInt(s.substring(8, 10));
            int hour = Integer.parseInt(s.substring(11, 13));
            int min = Integer.parseInt(s.substring(14, 16));
            int sec = Integer.parseInt(s.substring(17, 19));
            int ms = 0;
            if (s.length() > 20 && s.charAt(19) == '.') {
                int dotEnd = s.indexOf('Z', 20);
                if (dotEnd < 0) {
                    dotEnd = s.length();
                }
                String frac = s.substring(20, dotEnd);
                // Pad/truncate to 3 digits
                while (frac.length() < 3) {
                    frac += "0";
                }
                if (frac.length() > 3) {
                    frac = frac.substring(0, 3);
                }
                ms = Integer.parseInt(frac);
            }
            if (month < 0 || month > 11 || day < 1 || day > 31 || hour > 23
                    || min > 59 || sec > 60 || hour < 0 || min < 0 || sec < 0) {
                return -1;
            }
            // server-time is always UTC. Compute epoch millis directly rather
            // than via Calendar: CLDC lacks Calendar.set(y,m,d,h,m,s), keeps
            // getTimeInMillis() protected, and Calendar would apply local TZ.
            long days = daysFromCivil(year, month + 1, day);
            return ((days * 24 + hour) * 60 + min) * 60000L + sec * 1000L + ms;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Days since 1970-01-01 for a proleptic Gregorian date (Howard Hinnant's algorithm). */
    private static long daysFromCivil(int y, int m, int d) {
        if (m <= 2) {
            y -= 1;
        }
        int era = (y >= 0 ? y : y - 399) / 400;
        int yoe = y - era * 400;
        int mp = (m + 9) % 12;
        int doy = (153 * mp + 2) / 5 + d - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return (long) era * 146097 + doe - 719468;
    }

    /** Parse account name from account-notify/extended-join tag. */
    public static String parseAccount(String tags) {
        String acc = tagValue(tags, "account");
        return (acc == null || "*".equals(acc)) ? null : acc; // * means no account
    }

    /** Parse batch label from @batch= tag. */
    public static String parseBatch(String tags) {
        return tagValue(tags, "batch");
    }

    /**
     * Value of an exact tag key in an IRCv3 tag block ("@k1=v1;k2=v2 ..."),
     * or null if absent. Matches whole keys only, so "time" does not match
     * "+example/time", and stops at the first space so the message body is
     * never read as part of a tag.
     */
    private static String tagValue(String tags, String key) {
        if (tags == null || !tags.startsWith("@")) {
            return null;
        }
        int blockEnd = tags.indexOf(' ');
        if (blockEnd < 0) {
            blockEnd = tags.length();
        }
        int pos = 1;
        int klen = key.length();
        while (pos < blockEnd) {
            int semi = tags.indexOf(';', pos);
            int tagEnd = (semi < 0 || semi > blockEnd) ? blockEnd : semi;
            if (tagEnd - pos > klen && tags.charAt(pos + klen) == '='
                    && tags.regionMatches(false, pos, key, 0, klen)) {
                return tags.substring(pos + klen + 1, tagEnd);
            }
            pos = tagEnd + 1;
        }
        return null;
    }
}

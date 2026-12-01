package com.chatterbox.proto;

import java.util.Vector;

/**
 * DCC (Direct Client-to-Client) protocol support.
 *
 * Handles:
 *  - DCC SEND (file transfer)
 *  - DCC CHAT (direct encrypted chat)
 *  - Passive DCC (for firewalled clients)
 *
 * Pure CLDC, no UI deps. The Session will parse DCC offers and
 * create DccTransfer objects that the UI can present to the user.
 *
 * Note: On MIDP, ServerSocketConnection is optional. We use
 * ClientSocketConnection for outgoing, and listen for incoming
 * only if the platform supports it.
 */
public final class Dcc {

    public static final int TYPE_SEND = 0;
    public static final int TYPE_CHAT = 1;
    public static final int TYPE_PASSIVE = 2;

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_CONNECTING = 1;
    public static final int STATUS_TRANSFERRING = 2;
    public static final int STATUS_DONE = 3;
    public static final int STATUS_FAILED = 4;
    public static final int STATUS_CANCELLED = 5;

    private Dcc() {
    }

    /** Parse a CTCP DCC offer. Returns DccOffer or null if not a DCC. */
    public static DccOffer parseOffer(String ctcpBody) {
        if (ctcpBody == null) {
            return null;
        }
        Vector parts = words(ctcpBody);
        if (parts.size() < 4) {
            return null;
        }
        String type = ((String) parts.elementAt(0)).toUpperCase();
        if (!type.equals("DCC")) {
            return null;
        }
        String subType = ((String) parts.elementAt(1)).toUpperCase();
        String filename = (String) parts.elementAt(2);
        String ipStr = (String) parts.elementAt(3);
        long portL = parts.size() > 4 ? parseLongSafe((String) parts.elementAt(4)) : 0;
        int port = (portL >= 0 && portL <= 65535) ? (int) portL : 0;
        long size = parts.size() > 5 ? parseLongSafe((String) parts.elementAt(5)) : 0;
        if (size < 0) {
            size = 0;
        }

        int t = TYPE_SEND;
        if (subType.equals("CHAT")) {
            t = TYPE_CHAT;
        } else if (subType.equals("SEND")) {
            t = TYPE_SEND;
        } else if (subType.equals("PASSIVE")) {
            t = TYPE_PASSIVE;
        }

        DccOffer offer = new DccOffer();
        offer.type = t;
        offer.filename = filename;
        offer.ip = parseIp(ipStr);
        offer.port = port;
        offer.size = size;
        return offer;
    }

    /** Split on spaces, skipping empty tokens. Kept local so proto/ has no core/ deps. */
    private static Vector words(String s) {
        Vector v = new Vector();
        int len = s.length();
        int i = 0;
        while (i < len) {
            while (i < len && s.charAt(i) == ' ') {
                i++;
            }
            int start = i;
            while (i < len && s.charAt(i) != ' ') {
                i++;
            }
            if (i > start) {
                v.addElement(s.substring(start, i));
            }
        }
        return v;
    }

    /** Long.parseLong that returns -1 instead of throwing on peer-supplied junk. */
    private static long parseLongSafe(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Parse "1234567890" or "192.168.1.1" into long IP. Returns 0 if malformed. */
    private static long parseIp(String s) {
        if (s == null || s.length() == 0) {
            return 0;
        }
        if (s.indexOf('.') >= 0) {
            return parseDottedQuad(s);
        }
        // Some clients send the IP as a single decimal number.
        long ip = parseLongSafe(s);
        return (ip >= 0 && ip <= 0xFFFFFFFFL) ? ip : 0;
    }

    /** Parse "a.b.c.d" without String.split (absent on CLDC). Returns 0 if malformed. */
    private static long parseDottedQuad(String s) {
        long ip = 0;
        int octets = 0;
        int start = 0;
        int len = s.length();
        while (start <= len) {
            int dot = s.indexOf('.', start);
            int end = dot < 0 ? len : dot;
            if (end == start || end - start > 3 || octets == 4) {
                return 0;
            }
            int v = 0;
            for (int i = start; i < end; i++) {
                char c = s.charAt(i);
                if (c < '0' || c > '9') {
                    return 0;
                }
                v = v * 10 + (c - '0');
            }
            if (v > 255) {
                return 0;
            }
            ip = (ip << 8) | v;
            octets++;
            if (dot < 0) {
                break;
            }
            start = dot + 1;
        }
        return octets == 4 ? ip : 0;
    }

    /** Format IP long as dotted quad. */
    public static String formatIp(long ip) {
        return ((ip >> 24) & 0xFF) + "." + ((ip >> 16) & 0xFF) + "."
                + ((ip >> 8) & 0xFF) + "." + (ip & 0xFF);
    }

    /** Build a DCC SEND CTCP. */
    public static String buildSend(String filename, long ip, int port, long size) {
        return "DCC SEND " + filename + " " + ip + " " + port + " " + size;
    }

    /** Build a DCC CHAT CTCP. */
    public static String buildChat(long ip, int port) {
        return "DCC CHAT chat " + ip + " " + port;
    }

    /** DCC transfer/offer object. */
    public static final class DccOffer {
        public int type;
        public String filename;
        public long ip;
        public int port;
        public long size;
        public String sender;
        public String target; // channel or nick

        public String getIpString() {
            return formatIp(ip);
        }
    }

    /** Active transfer state. */
    public static final class DccTransfer {
        public DccOffer offer;
        public int status = STATUS_PENDING;
        public long bytesDone = 0;
        public long startTime = System.currentTimeMillis();
        public String errorMessage;
        public java.io.InputStream in;
        public java.io.OutputStream out;
        /**
         * Platform connection handle (a javax.microedition.io.SocketConnection
         * on device). Typed as Object so proto/ stays free of MIDP deps;
         * java.net.Socket does not exist on CLDC.
         */
        public Object connection;

        public long getSpeed() {
            long elapsed = System.currentTimeMillis() - startTime;
            if (elapsed == 0) {
                return 0;
            }
            return (bytesDone * 1000L) / elapsed; // bytes/sec
        }

        public int getPercent() {
            if (offer.size <= 0) {
                return 0;
            }
            return (int) ((bytesDone * 100L) / offer.size);
        }
    }
}
package com.chatterbox.core;

/**
 * Fixed-capacity ring buffer of {@link Message}. One per channel and one for
 * each private-message tab.
 *
 * Assumptions:
 *  - Capacity is fixed at construction (200 for chat history per the spec).
 *  - All methods are synchronized; the reader thread writes while the MIDlet
 *    thread reads.
 *  - Dropping the oldest line is silent. An unread counter tells the user
 *    activity happened even if it scrolled past.
 *  - We also track a monotonically increasing sequence number so the view can
 *    tell "am I looking at the newest message?" without comparing indices,
 *    which is impossible once the ring wraps.
 */
public final class MessageRing {

    public static final int DEFAULT_CAPACITY = 200;

    private Message[] items;
    private int head;      // index of the oldest item
    private int size;
    private long seq = 0;  // total ever added

    public MessageRing() {
        this(DEFAULT_CAPACITY);
    }

    public MessageRing(int capacity) {
        if (capacity < 1) {
            capacity = 1;
        }
        items = new Message[capacity];
    }

    public synchronized void add(Message m) {
        if (m == null) {
            return;
        }
        if (size == items.length) {
            // Full: overwrite the oldest, advance head.
            items[head] = m;
            head = (head + 1) % items.length;
        } else {
            items[(head + size) % items.length] = m;
            size++;
        }
        seq++;
    }

    public synchronized Message get(int i) {
        if (i < 0 || i >= size) {
            return null;
        }
        return items[(head + i) % items.length];
    }

    public synchronized int size() {
        return size;
    }

    public synchronized int capacity() {
        return items.length;
    }

    public synchronized long sequence() {
        return seq;
    }

    public synchronized void clear() {
        for (int i = 0; i < items.length; i++) {
            items[i] = null;
        }
        head = 0;
        size = 0;
        // Advance (never reset) seq: the view uses it as a change token, so
        // a clear must look like a change or the old lines stay on screen.
        seq++;
    }

    /**
     * Copy to an array, oldest first. Used by the renderer so it can work
     * outside the lock.
     */
    public synchronized Message[] snapshot() {
        Message[] out = new Message[size];
        for (int i = 0; i < size; i++) {
            out[i] = items[(head + i) % items.length];
        }
        return out;
    }

    /**
     * Compact the ring into 'capacity' or fewer messages, keeping the most
     * recent ones. Used by the RMS log writer.
     *
     * Two passes, oldest-first appends: the old newest-first insert(0) loop
     * memmoved the whole buffer per line (O(n^2)) on every log flush.
     */
    public synchronized void dumpTo(StringBuffer sb, int maxChars) {
        // Pass 1 (newest first): find the oldest index that still fits, so the
        // newest lines survive. The first line is always kept, even if huge.
        int keepFrom = 0;
        int total = 0;
        for (int i = size - 1; i >= 0; i--) {
            Message m = get(i);
            if (m == null) {
                continue;
            }
            int len = lineLength(m);
            if (total + len > maxChars && total > 0) {
                keepFrom = i + 1;
                break;
            }
            total += len;
            keepFrom = i;
        }
        // Pass 2 (oldest first): append in chronological order.
        for (int i = keepFrom; i < size; i++) {
            Message m = get(i);
            if (m == null) {
                continue;
            }
            sb.append('[').append(m.timeStamp()).append("] ");
            sb.append(m.nick).append(' ').append(m.text).append('\n');
        }
    }

    /** Rendered length of one dump line, without building the string. */
    private static int lineLength(Message m) {
        // "[" + stamp + "] " + nick + " " + text + "\n"
        return m.timeStamp().length() + m.nick.length() + m.text.length() + 5;
    }
}

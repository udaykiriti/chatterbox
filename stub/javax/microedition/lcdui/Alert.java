package javax.microedition.lcdui;

/** JSR 118 javax.microedition.lcdui.Alert (compile stub, mirrors the real API). */
public class Alert extends Displayable {
    public static final int FOREVER = -2;

    public Alert(String title) {}

    public Alert(String title, String alertText, Image alertImage, AlertType alertType) {}

    public void setTimeout(int time) {}
    public int getTimeout() { return FOREVER; }
    public void setString(String str) {}
    public String getString() { return ""; }
    public void setType(AlertType type) {}
    public AlertType getType() { return null; }
}

package planningpet.common.view;

import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** 물음 창이 보이는 글. 글은 화면과 같은 JLabel에서 읽는다(JOptionPane.getMessage는 처음 글이다). */
public final class PaneText {
    private PaneText() {
    }

    public static String text(Container in) {
        String out = "";
        for (Component c : in.getComponents()) {
            out += c instanceof JLabel l && l.getText() != null ? l.getText() : c instanceof Container k ? text(k) : "";
        }
        return out;
    }

    /** pane의 글이 바뀌기를 5초까지 기다린 뒤의 글. 실제 타이머가 바꾸는 글을 본다. 이벤트 스레드에서 부르지 않는다. */
    public static String changed(JOptionPane pane) {
        CountDownLatch done = new CountDownLatch(1);
        watch(pane, done);
        try {
            done.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        return text(pane);
    }

    /** 칸의 글이 바뀌기를 5초까지 기다린 뒤의 글. */
    public static String changed(JTextField field) {
        CountDownLatch done = new CountDownLatch(1);
        field.getDocument().addUndoableEditListener(e -> done.countDown());
        try {
            done.await(5, TimeUnit.SECONDS);
            SwingUtilities.invokeAndWait(() -> { });
        } catch (InterruptedException | InvocationTargetException e) {
            throw new IllegalStateException(e);
        }
        return field.getText();
    }

    private static void watch(Container in, CountDownLatch done) {
        for (Component c : in.getComponents()) {
            c.addPropertyChangeListener("text", e -> done.countDown());
            if (c instanceof Container k) {
                watch(k, done);
            }
        }
    }
}

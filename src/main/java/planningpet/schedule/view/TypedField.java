package planningpet.schedule.view;

import java.awt.Color;
import java.text.ParseException;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.text.DefaultFormatterFactory;
import planningpet.common.view.Theme;
import planningpet.common.view.Ui;
import planningpet.schedule.model.Typed;

/**
 * 칸에 쳐 넣은 글을 Typed로 읽어 넣고 맞췄으면 흐린 글, 받지 않았으면 빨간 글을 칸 아래에 보인다(D-98).
 * Typed가 돌려주는 값은 분이라 value가 칸 값으로 바꾼다(docs/porting/typed.md C1c).
 */
final class TypedField {
    final JLabel notice = new JLabel();
    private final Runnable relayout;
    private Object about; // 글이 말하는 칸 값
    private String plain = ""; // 접기 전 글
    /** 칸에 글을 쳐 넣어 읽은 적이 있는가. 일정 입력 창은 그 뒤 30분 안내를 숨긴다(D-98). */
    boolean typed;
    /** 0보다 크면 글을 이 너비(px) 안에서 낱말 사이로 접는다(시각 고치기 창, D-98). */
    IntSupplier wrap = () -> 0;

    /** reader는 칸에 친 글을 읽고, value는 읽은 분을 칸 값으로 바꾸고, relayout은 글이 바뀐 뒤 창 크기를 다시 맞춘다. */
    TypedField(JSpinner spinner, Function<String, Typed.Read> reader, IntFunction<Object> value, Runnable relayout) {
        this.relayout = relayout;
        JFormattedTextField field = ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
        notice.setFont(Theme.font(12));
        notice.setVerticalAlignment(JLabel.TOP);
        notice.setVisible(false);
        field.setFormatterFactory(new DefaultFormatterFactory(new JFormattedTextField.AbstractFormatter() {
            @Override
            public Object stringToValue(String text) throws ParseException {
                Object now = spinner.getValue();
                if (text.equals(String.valueOf(now))) {
                    return now;
                }
                typed = true;
                Typed.Read r = reader.apply(text);
                Object read = r.rejected() ? now : value.apply(r.value());
                show(r.notice(), r.rejected() ? Theme.SUNDAY : Theme.INK_DIM, read);
                if (r.rejected()) {
                    throw new ParseException(text, 0);
                }
                return read;
            }

            @Override
            public String valueToString(Object v) {
                return v == null ? "" : v.toString();
            }
        }));
    }

    /** 글을 보이거나(text가 null이면) 지운다. 글이 늘거나 줄면 창 크기를 다시 맞춘다. */
    private void show(String text, Color color, Object value) {
        about = text == null ? null : value;
        plain = text == null ? "" : text;
        notice.setForeground(color);
        notice.setVisible(text != null);
        refold();
    }

    /** 보이는 글을 지금의 wrap 폭으로 다시 접고 창 크기를 맞춘다. 값을 넣은 뒤 칸 묶음 폭이 바뀌면 부른다. */
    void refold() {
        int w = wrap.getAsInt();
        notice.setText(w > 0 && !plain.isEmpty() ? Ui.wrap(plain, notice, w) : plain);
        relayout.run();
    }
}

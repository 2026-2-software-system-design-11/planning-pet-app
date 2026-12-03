package planningpet.schedule.view;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import planningpet.app.model.AppData;
import planningpet.schedule.model.DialogEvents.By;
import planningpet.schedule.model.DialogEvents.From;
import planningpet.schedule.model.ListEvents;
import planningpet.schedule.model.ListPlace;
import planningpet.schedule.model.Task;

/** 할 일 줄의 오른쪽 버튼 메뉴: 수정, 삭제(05 홈 "할 일 고치기와 지우기", docs/porting/task-rows.md S3y). */
final class TaskMenu {
    private TaskMenu() {
    }

    /** 뜨면 사용 기록에 남기는 메뉴. place는 누른 자리다. */
    static JPopupMenu of(AppData data, ListPlace place, BiConsumer<Task, By> onEdit, BiConsumer<Task, By> onDelete, Task t) {
        By by = new By(From.MENU, place);
        JPopupMenu menu = of(x -> onEdit.accept(x, by), x -> onDelete.accept(x, by), t);
        menu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                data.usage().record(() -> ListEvents.menuOpened(place, t));
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
            }
        });
        return menu;
    }

    /** 부를 때마다 새 메뉴다. 고르면 그 할 일을 onEdit이나 onDelete에 넘긴다. 여는 창은 S4와 삭제 확인이 잇는다. */
    static JPopupMenu of(Consumer<Task> onEdit, Consumer<Task> onDelete, Task t) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem edit = new JMenuItem("수정");
        edit.addActionListener(e -> onEdit.accept(t));
        JMenuItem delete = new JMenuItem("삭제");
        delete.addActionListener(e -> onDelete.accept(t));
        menu.add(edit);
        menu.add(delete);
        return menu;
    }
}

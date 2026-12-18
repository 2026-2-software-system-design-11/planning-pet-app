package planningpet.shop.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import planningpet.app.controller.AppController;
import planningpet.app.model.AppData;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.ThemeOn;
import planningpet.shop.controller.ShopController;
import planningpet.shop.model.ItemId;
import planningpet.usage.Recorded;

/** 상점 칸이 남기는 사용 로그(docs/research/usage-log.md 2-5). 이름과 항목은 검증에 쓴 시뮬레이터와 같다. */
@ExtendWith(ThemeOn.class)
class ShopPanelUsageTest {
    private final AppData data = Apps.data("2026-11-16T10:00");
    private final MemoryStore store = new MemoryStore();
    private final Recorded usage = new Recorded();
    private final AppController app = new AppController(data, store, e -> { }, usage.log);
    private ShopPanel shop;

    @BeforeEach
    void make() {
        shop = new ShopPanel(data, new ShopController(data, app));
        shop.hold = Runnable::run;
    }

    /** 앱에서처럼 Swing 스레드에서 검색 칸 글을 바꾸고, 사건이 끝난 뒤 보는 것까지 기다린다. */
    private void type(String text) {
        try {
            SwingUtilities.invokeAndWait(() -> shop.search.setText(text));
            SwingUtilities.invokeAndWait(() -> { });
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private void answer(int answer) {
        shop.ask = (title, p) -> answer;
    }

    /** 카드를 고르고 구매하기를 누르고 확인 창에서 구매하기를 고르면, 구매 퍼널의 마지막 네 이벤트가 차례대로 남는다. */
    @Test
    void buyFunnel() {
        data.setPoints(50);
        answer(1);
        shop.select(ItemId.YARN_BALL);
        shop.action.doClick();
        assertEquals(List.of(
                "상점 조작/카드 고름과 고르기 풂 {\"아이템\": \"YARN_BALL\", \"가격\": 40, \"동작\": \"고름\", \"살 수 있는지\": true, \"보유\": false} 50 null",
                "상점 조작/동작 단추 누름 {\"아이템\": \"YARN_BALL\", \"단추\": \"구매하기\"} 50 null",
                "저장된 행동/아이템 사기 {\"전 포인트\": 50} 10 true",
                "상점 조작/구매 확인 창의 답과 결과 {\"아이템\": \"YARN_BALL\", \"답\": \"구매하기\", \"결과\": \"샀음\"} 10 null"),
                usage.events(true));
    }

    /** 확인 창에서 취소하거나 창을 닫으면 결과 없이 답만 남는다. 저장에 실패하면 결과가 저장 실패다. */
    @Test
    void cancelCloseAndFailedSave() {
        data.setPoints(100);
        shop.select(ItemId.BONE);
        answer(0);
        shop.action.doClick();
        answer(-1);
        shop.action.doClick();
        store.failing = true;
        answer(1);
        shop.action.doClick();
        List<String> answers = usage.events().stream().filter(e -> e.contains("구매 확인 창")).toList();
        assertEquals(List.of(
                "상점 조작/구매 확인 창의 답과 결과 {\"아이템\": \"BONE\", \"답\": \"취소\", \"결과\": null}",
                "상점 조작/구매 확인 창의 답과 결과 {\"아이템\": \"BONE\", \"답\": \"창 닫기\", \"결과\": null}",
                "상점 조작/구매 확인 창의 답과 결과 {\"아이템\": \"BONE\", \"답\": \"구매하기\", \"결과\": \"저장 실패\"}"), answers);
    }

    /** 같은 카드를 다시 누르면 고르기 풂이다. 검색어는 남기지 않고 칸이 비었는지 바뀔 때만 남긴다. 분류 탭, 화살표, 미리보기, 왼쪽 메뉴. */
    @Test
    void otherShopOperations() {
        shop.select(ItemId.RUG);
        shop.select(ItemId.RUG);
        type("러");
        type("러그");
        type("");
        shop.ownedMode.doClick();
        shop.previewToggle.doClick();
        assertEquals(List.of(
                "상점 조작/카드 고름과 고르기 풂 {\"아이템\": \"RUG\", \"가격\": 100, \"동작\": \"고름\", \"살 수 있는지\": false, \"보유\": false}",
                "상점 조작/카드 고름과 고르기 풂 {\"아이템\": \"RUG\", \"가격\": 100, \"동작\": \"풂\"}",
                "상점 조작/검색 {\"검색 칸\": \"글이 생김\"}",
                "상점 조작/검색 {\"검색 칸\": \"빔\"}",
                "상점 조작/왼쪽 메뉴 바꿈 {\"메뉴\": \"보유한 아이템\"}",
                "상점 조작/미리보기 켜고 끔 {\"미리보기\": \"끔\"}"), usage.events());
    }
}

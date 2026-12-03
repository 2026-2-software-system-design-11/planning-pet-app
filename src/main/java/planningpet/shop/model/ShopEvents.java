package planningpet.shop.model;

import planningpet.app.model.AppData;
import planningpet.usage.model.Event;

/** 상점 칸의 사용 기록(docs/data/events-e.md). 검색어는 받지 않고 글자 수만 받는다. */
public final class ShopEvents {
    private ShopEvents() {
    }

    public enum Action { MODE, CATEGORY, PREV, NEXT }

    public enum Mode { SHOP, OWNED }

    /** 분류 탭. 화면의 차례다. */
    public enum Category { ALL, FURNITURE, DECOR, TOY, ETC }

    private enum Put { PLACED, REMOVED }

    private enum FoundBy { SEARCH, CATEGORY, ALL }

    /** value는 메뉴나 분류이고 화살표면 null이다. cards는 보이는 카드의 수다. */
    public static Event viewChanged(Action action, Enum<?> value, int cards) {
        return Event.of("shop_view_changed").with("action", action).with("value", value).with("cards", cards);
    }

    public static Event searched(int len, int results, Mode mode) {
        return Event.of("shop_searched").with("len", len).with("result_count", results).with("mode", mode);
    }

    public static Event previewToggled(boolean on) {
        return Event.of("preview_toggled").with("on", on);
    }

    /** 산 뒤의 data다. */
    public static Event bought(AppData data, ItemId item) {
        return Event.of("item_bought").with("item", item).with("price", Shop.price(item)).with("balance_after", data.getPoints())
                .with("catalog_size", ItemId.values().length);
    }

    /** 되판 뒤의 data다. got은 돌려준 포인트다. */
    public static Event sold(AppData data, ItemId item, int got) {
        return Event.of("item_sold").with("item", item).with("price", got).with("balance_after", data.getPoints());
    }

    /** 놓거나 치운 뒤의 data다. */
    public static Event placed(AppData data, ItemId item, boolean on) {
        return Event.of("item_placed").with("item", item).with("action", on ? Put.PLACED : Put.REMOVED)
                .with("placed_count", data.getPlacedItems().size());
    }

    /** searching은 검색 칸에 글이 있는가이다. */
    public static Event selected(AppData data, Item item, Category category, boolean searching, Mode mode) {
        boolean owned = data.getOwnedItems().contains(item.id());
        FoundBy by = searching ? FoundBy.SEARCH : category != Category.ALL ? FoundBy.CATEGORY : FoundBy.ALL;
        return Event.of("item_selected").with("item", item.id()).with("price", item.price()).with("points", data.getPoints())
                .with("lack", owned ? 0 : Math.max(0, item.price() - data.getPoints())).with("owned", owned)
                .with("placed", data.getPlacedItems().contains(item.id())).with("via_category", category).with("mode", mode)
                .with("found_by", by);
    }
}

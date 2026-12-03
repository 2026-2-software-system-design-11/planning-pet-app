package planningpet.pet.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import planningpet.app.model.AppData;
import planningpet.app.controller.AppController;
import planningpet.app.model.Apps;
import planningpet.app.model.MemoryStore;
import planningpet.common.view.Input;
import planningpet.common.view.PressClock;
import planningpet.common.view.Snap;
import planningpet.common.view.Theme;
import planningpet.pet.controller.PetController;
import planningpet.pet.model.PetKind;
import planningpet.pet.model.PetState;
import planningpet.pet.model.Pose;
import planningpet.pet.model.Slot;
import planningpet.pet.model.WearId;
import planningpet.reward.controller.RewardController;
import planningpet.schedule.model.Tasks;
import planningpet.shop.model.ItemId;

/** 나의 방의 방 그림과 아이템, 펫. 번호는 docs/porting/room.md S7c, S7d 2절. 그림을 프로토타입과 견주지 않고 상자와 칠한 픽셀을 본다. */
class RoomViewTest {
    private final AppData data = Apps.data("2026-11-16T10:00", Tasks.task("숙제", Tasks.d(16)).task());
    private final List<String> errors = new ArrayList<>();
    private final MemoryStore store = new MemoryStore();
    private final AppController app = new AppController(data, store, errors::add);
    private final RoomView room = new RoomView(data, app.getBubble());

    /** placed를 가지고 놓은 방을 768x512(방 그림의 절반, 그림 상자가 칸과 같다)로 그린다. */
    private BufferedImage paint(Set<ItemId> owned, Set<ItemId> placed) {
        data.setOwnedItems(owned);
        data.setPlacedItems(placed);
        return Snap.paint(room, 768, 512);
    }

    /** 두 그림에서 픽셀이 다른 곳을 모두 담는 가장 작은 상자. 다른 곳이 없으면 null이다. */
    private static Rectangle changed(BufferedImage a, BufferedImage b) {
        Rectangle box = null;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    box = box == null ? new Rectangle(x, y, 1, 1) : box.union(new Rectangle(x, y, 1, 1));
                }
            }
        }
        return box;
    }

    /** 768x512 그림 상자 안 아이템 자리. */
    private static Rectangle slot(ItemId id) {
        return RoomView.slot(RoomView.BEHIND.get(id), 768, 512);
    }

    /** 40x40 투명 그림의 자리 (0, 0, 30, 30)에 im을 그린 뒤 칠한 픽셀의 상자(왼쪽, 위, 오른쪽, 아래). */
    private static String drawn(ItemId id, BufferedImage im) {
        BufferedImage out = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        RoomView.item(g, id, im, new Rectangle(0, 0, 30, 30));
        g.dispose();
        Rectangle box = changed(out, new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB));
        return box.x + " " + box.y + " " + (box.x + box.width - 1) + " " + (box.y + box.height - 1);
    }

    /** 방 그림(1536x1024)이 칸을 덮는 가장 작은 배율의 상자다. 넘치는 높이는 0.65를 위에서 자르고, 넘치는 폭은 양쪽에 나눈다. */
    @Test
    void eRoom2Frame() {
        room.setSize(800, 400);
        assertEquals(new Rectangle(0, -87, 800, 534), room.frame());
        room.setSize(400, 600);
        assertEquals(new Rectangle(-250, 0, 900, 600), room.frame());
        room.setSize(768, 512);
        assertEquals(new Rectangle(0, 0, 768, 512), room.frame());
    }

    /** 자리는 그림 상자에 대한 비율을 버림한 상자다. 액자만 가운데, 나머지(소파, 걸이 화분)는 아래에 붙인다. */
    @Test
    void eRoom3SlotsAndAlignment() {
        Set<ItemId> all = new HashSet<>(RoomView.BEHIND.keySet());
        all.addAll(RoomView.FRONT.keySet());
        assertEquals(List.of(Set.of(ItemId.values()), 13), List.of(all, RoomView.BEHIND.size() + RoomView.FRONT.size()));
        assertEquals(new Rectangle(175, 470, 170, 170), RoomView.slot(RoomView.BEHIND.get(ItemId.SOFA), 1000, 1000));
        assertEquals(new Rectangle(120, 780, 85, 100), RoomView.slot(RoomView.BEHIND.get(ItemId.CUSHION), 1000, 1000));
        assertEquals(new Rectangle(134, 240, 130, 87), slot(ItemId.SOFA));
        BufferedImage wide = new BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = wide.createGraphics();
        g.fillRect(0, 0, 20, 10);
        g.dispose();
        assertEquals("0 15 29 29", drawn(ItemId.SOFA, wide));
        assertEquals("0 7 29 21", drawn(ItemId.FRAME, wide));
        assertEquals("0 15 29 29", drawn(ItemId.HANGING_PLANT, wide));
    }

    /** 놓인 아이템만 그 자리 안에 그린다. 가졌지만 놓지 않은 것은 그리지 않고, 미리보기 아이템은 놓지 않았어도 그린다. */
    @Test
    void eRoom4PlacedAndPreview() {
        BufferedImage empty = paint(Set.of(), Set.of());
        assertNull(changed(empty, paint(Set.of(ItemId.CUSHION), Set.of())));
        BufferedImage rug = paint(Set.of(ItemId.RUG), Set.of(ItemId.RUG));
        Rectangle got = changed(empty, rug);
        assertTrue(got != null && slot(ItemId.RUG).contains(got), String.valueOf(got));
        assertNull(room.getPreviewItem());
        room.setPreviewItem(ItemId.SOFA);
        assertEquals(ItemId.SOFA, room.getPreviewItem());
        got = changed(rug, Snap.paint(room, 768, 512));
        assertTrue(got != null && slot(ItemId.SOFA).contains(got), String.valueOf(got));
    }

    /** 벽, 뒤 벽 왼쪽부터, 바닥 뒤에서 앞 차례로 그리고 화분만 펫 앞이다. 화분 자리를 고양이 위로 옮겨 그리면 겹친 픽셀은 화분이 위다. */
    @Test
    void eRoom5Order() {
        assertEquals(List.of(ItemId.FRAME, ItemId.HANGING_PLANT, ItemId.BOOKSHELF, ItemId.SOFA, ItemId.LAMP, ItemId.DESK,
                ItemId.CAT_TOWER, ItemId.WOOD_BED, ItemId.RUG, ItemId.CUSHION, ItemId.YARN_BALL, ItemId.BONE),
                List.copyOf(RoomView.BEHIND.keySet()));
        assertEquals(List.of(ItemId.PLANT), List.copyOf(RoomView.FRONT.keySet()));
        double[] at = RoomView.FRONT.put(ItemId.PLANT, new double[] {0.40, 0.55, 0.20, 0.30});
        try {
            BufferedImage empty = Snap.paint(new RoomView(data), 768, 512);
            BufferedImage pet = paint(Set.of(), Set.of());
            BufferedImage plant = paint(Set.of(ItemId.PLANT), Set.of(ItemId.PLANT));
            BufferedImage alone = Snap.paint(new RoomView(data), 768, 512);
            int shared = 0;
            int plantOnTop = 0;
            for (int y = 0; y < 512; y++) {
                for (int x = 0; x < 768; x++) {
                    if (pet.getRGB(x, y) != empty.getRGB(x, y) && alone.getRGB(x, y) != empty.getRGB(x, y)) {
                        shared++;
                        plantOnTop += plant.getRGB(x, y) == alone.getRGB(x, y) ? 1 : 0;
                    }
                }
            }
            assertTrue(shared > 0 && plantOnTop > shared / 2, plantOnTop + " / " + shared);
        } finally {
            RoomView.FRONT.put(ItemId.PLANT, at);
        }
    }

    /** 칸이 0x0이어도 그린다. 둥근 모서리(IMAGE_RADIUS) 밖은 칠하지 않는다. */
    @Test
    void eRoom6EmptyAndCorners() {
        Snap.paint(room, 0, 0);
        BufferedImage im = Snap.paint(room, 768, 512);
        assertEquals(0, im.getRGB(0, 0) >>> 24);
        assertEquals(0, im.getRGB(767, 511) >>> 24);
        assertEquals(255, im.getRGB(384, 256) >>> 24);
        assertEquals(255, im.getRGB(Theme.IMAGE_RADIUS / 2, 0) >>> 24);
    }

    /** 그림이 없는 아이템은 자리에 흰 반투명 상자, MINT_LINE 테두리, 가운데 위 상자 아이콘(ICON), 아래 이름(INK)이다. */
    @Test
    void eRoom7NoPicture() {
        BufferedImage out = new BufferedImage(70, 70, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        RoomView.item(g, ItemId.CUSHION, null, new Rectangle(0, 0, 60, 60));
        g.dispose();
        assertEquals(RoomView.EMPTY.getRGB(), out.getRGB(3, 30));
        assertEquals(Theme.MINT_LINE.getRGB(), out.getRGB(0, 30));
        assertTrue(count(out, 15, 9, 30, 30, Theme.ICON.getRGB()) > 0, "상자 아이콘");
        assertTrue(count(out, 0, 40, 60, 20, Theme.INK.getRGB()) > 0, "이름");
    }

    /** 상자 (x0, y0)부터 w x h 안에서 rgb 그대로인 픽셀의 수. */
    private static int count(BufferedImage im, int x0, int y0, int w, int h, int rgb) {
        int n = 0;
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                n += im.getRGB(x, y) == rgb ? 1 : 0;
            }
        }
        return n;
    }

    /** 고양이 나비(고름)와 강아지 바둑이를 둔다. */
    private PetState addDog() {
        PetState dog = new PetState(PetKind.DOG, "바둑이");
        data.addPet(dog);
        return dog;
    }

    /** 펫 하나는 0.495, 둘은 0.40과 0.60이다. 바닥은 그림 높이 0.82와 보이는 높이 - 8 가운데 작은 쪽, 상자는 칸 폭 0.165와 높이 0.62 가운데 작은 쪽. */
    @Test
    void eRoom8PetSpots() {
        room.setSize(768, 512);
        assertEquals(new Rectangle(380, 419, 126, 126), room.spot(0, 1, room.frame()));
        assertEquals(new Rectangle(307, 419, 126, 126), room.spot(0, 2, room.frame()));
        assertEquals(new Rectangle(460, 419, 126, 126), room.spot(1, 2, room.frame()));
        room.setSize(400, 600);
        assertEquals(new Rectangle(445, 491, 66, 66), room.spot(0, 1, room.frame()));
        room.setSize(1200, 300);
        assertEquals(new Rectangle(-325, 617), new Rectangle(room.frame().y, room.spot(0, 1, room.frame()).y));
        assertEquals(186, room.spot(0, 1, room.frame()).width);
    }

    /** 강아지(고르지 않음)를 저장된 자세, 장신구, 단계 그림으로 그린다. 바뀐 픽셀은 강아지 자리 안이다(3단계 그림은 꼬리가 오른쪽으로 길다, D-124). */
    @Test
    void eRoom9SavedLook() {
        PetState dog = addDog();
        Rectangle column = new Rectangle(460 - 66, 0, 140, 512);
        BufferedImage sit = paint(Set.of(), Set.of());
        dog.setPose(Pose.SLEEP);
        Rectangle got = changed(sit, paint(Set.of(), Set.of()));
        assertTrue(got != null && column.contains(got), "자세 " + got);
        dog.setPose(Pose.SIT);
        dog.setWear(Map.of(Slot.ACCESSORY, WearId.FLOWER_PIN));
        got = changed(sit, paint(Set.of(), Set.of()));
        assertTrue(got != null && column.contains(got), "장신구 " + got);
        dog.setWear(Map.of());
        dog.setExp(100000);
        got = changed(sit, paint(Set.of(), Set.of()));
        assertTrue(got != null && column.contains(got) && got.y < 419 - 69, "3단계 " + got);
    }

    /** 하트 둘과 강조선은 고른 펫 머리 위에만 그린다. 고른 펫을 바꾸면 그쪽으로 옮긴다. */
    @Test
    void eRoom10HeartsOnActive() {
        addDog();
        int rgb = Theme.HEART.getRGB();
        BufferedImage cat = paint(Set.of(), Set.of());
        assertTrue(count(cat, 225, 250, 150, 150, rgb) > 0 && count(cat, 385, 250, 150, 150, rgb) == 0, "고양이");
        data.setActiveKind(PetKind.DOG);
        BufferedImage dog = paint(Set.of(), Set.of());
        assertTrue(count(dog, 225, 250, 150, 150, rgb) == 0 && count(dog, 385, 250, 150, 150, rgb) > 0, "강아지");
    }

    /** 미리보기 방은 펫이 있어도 펫과 하트를 그리지 않는다(펫이 없는 방과 같은 그림). */
    @Test
    void ePat3PreviewHasNoPets() {
        RoomView previewRoom = new RoomView(data);
        BufferedImage preview = Snap.paint(previewRoom, 768, 512);
        assertEquals(List.of(0, 0), List.of(previewRoom.getMouseListeners().length,
                previewRoom.getMouseMotionListeners().length));
        data.clearPets();
        assertNull(changed(preview, Snap.paint(room, 768, 512)));
    }

    /** 고양이만 있으면 말풍선은 하트 하나다. 고양이 꼬리 위 (397, 294) 44x40 흰 바탕 가운데에 하트가 있다. */
    @Test
    void tTalk12HeartOnly() {
        BufferedImage im = paint(Set.of(), Set.of());
        assertNull(room.line());
        assertEquals(new Rectangle(397, 294, 44, 40), RoomView.bubbleBox(-1, 380 + 25, 348 - 4, 0, 768));
        assertEquals(Theme.CARD_TOP.getRGB(), im.getRGB(400, 314));
        assertTrue(count(im, 408, 304, 22, 22, Theme.HEART.getRGB()) > 0, "하트");
    }

    /** 강아지를 이름 " "로 데려오면 방 말풍선이 데려온 인사이고 고른 강아지 위다. 다시 그려도 남고 다음 변경에 하트로 돌아간다. */
    @Test
    void tTalk13AdoptedLine() {
        BufferedImage cat = paint(Set.of(), Set.of());
        new PetController(data, app).adopt(PetKind.DOG, " ");
        assertEquals("안녕, 나는 바둑이야. 이제 경험치는 내가 받을게!", room.line());
        assertEquals(PetKind.DOG, room.talker().getKind());
        BufferedImage said = Snap.paint(room, 768, 512);
        assertEquals("안녕, 나는 바둑이야. 이제 경험치는 내가 받을게!", room.line());
        Snap.paint(room, 768, 512);
        app.change("다음 변경", () -> { });
        assertNull(room.line());
        assertTrue(changed(cat, said) != null && List.of().equals(errors), String.valueOf(errors));
    }

    /** 말이 있으면 글 폭 + 54 x 36이고 꼬리 위 가운데, 하트 하나면 44x40이고 꼬리에서 8 왼쪽이다. 왼쪽 끝은 10부터 폭 - 상자 - 10까지다. */
    @Test
    void eRbub2BubbleBox() {
        assertEquals(new Rectangle(332, 298, 154, 36), RoomView.bubbleBox(100, 409, 344, 0, 768));
        assertEquals(new Rectangle(10, 298, 154, 36), RoomView.bubbleBox(100, 20, 344, 0, 768));
        assertEquals(new Rectangle(604, 298, 154, 36), RoomView.bubbleBox(100, 760, 344, 0, 768));
        assertEquals(new Rectangle(10, 60, 44, 40), RoomView.bubbleBox(-1, 5, 110, 0, 768));
        assertEquals(new Rectangle(714, 60, 44, 40), RoomView.bubbleBox(-1, 765, 110, 0, 768));
    }

    /** 산 뒤 말은 고른 펫(고양이) 위 말풍선이다. 강아지가 있어도 고양이 머리 위에 흰 꼬리가 있다. */
    @Test
    void eRbub1BoughtLineOnActive() {
        addDog();
        app.change("아이템 사기", () -> app.sayInRoom("쿠션 고마워!"));
        BufferedImage im = paint(Set.of(), Set.of());
        assertEquals("쿠션 고마워!", room.line());
        assertEquals(PetKind.CAT, room.talker().getKind());
        assertEquals(Theme.CARD_TOP.getRGB(), im.getRGB(307 + 25, 338));
    }

    /** 고른 고양이와 강아지. 강아지를 누르면 강아지 위 말풍선이 "멍멍, 좋아!"이고 고른 펫, 메인 말, 저장은 그대로다. 할 일을 끝내면 하트다. */
    @Test
    void tTalk22PatTheDog() {
        addDog();
        app.say("오늘 할 일 3개 남았어.", null);
        room.setSize(768, 512);
        Input.mouse(room, MouseEvent.MOUSE_CLICKED, 460, 400);
        assertEquals(List.of("멍멍, 좋아!", PetKind.DOG, PetKind.CAT, "오늘 할 일 3개 남았어.", 0), List.of(room.line(),
                room.talker().getKind(), data.activePet().getKind(), app.getBubble().getLine(), store.saves));
        new RewardController(data, app).complete(data.getBook().getTasks().get(0));
        assertNull(room.line());
        assertEquals(PetKind.CAT, room.talker().getKind());
    }

    /** 한 번 말이 있어도 누른 펫의 말이 먼저다. 다시 그려도 남고 다음 데이터 변경에 둘 다 비워져 하트로 돌아간다. */
    @Test
    void eRbub3PatLineLasts() {
        app.change("아이템 사기", () -> app.sayInRoom("쿠션 고마워!"));
        room.pat(PetKind.CAT);
        Snap.paint(room, 768, 512);
        Snap.paint(room, 768, 512);
        assertEquals("야옹, 좋아!", room.line());
        app.change("다음 변경", () -> { });
        assertNull(room.line());
    }

    /** 펫 상자는 발 아래부터 그린 높이, 폭은 상자의 5분의 4다(768x512의 고양이는 330, 348, 100x71). 빈 바닥은 펫이 없다. */
    @Test
    void ePat1PetAt() {
        room.setSize(768, 512);
        assertEquals(List.of(PetKind.CAT, PetKind.CAT, PetKind.CAT), List.of(room.petAt(380, 400), room.petAt(429, 400),
                room.petAt(380, 348)));
        for (int[] p : new int[][] {{329, 400}, {430, 400}, {380, 347}, {380, 419}, {100, 450}}) {
            assertNull(room.petAt(p[0], p[1]), p[0] + ", " + p[1]);
        }
        room.setSize(400, 600);
        assertEquals(PetKind.CAT, room.petAt(200, 470));
        assertNull(room.petAt(168, 470));
    }

    /** 펫 위에서는 손 커서, 빈 곳에서는 기본 커서다. */
    @Test
    void ePat2HandCursor() {
        room.setSize(768, 512);
        Input.mouse(room, MouseEvent.MOUSE_MOVED, 380, 400);
        assertEquals(Cursor.HAND_CURSOR, room.getCursor().getType());
        Input.mouse(room, MouseEvent.MOUSE_MOVED, 100, 450);
        assertEquals(Cursor.DEFAULT_CURSOR, room.getCursor().getType());
    }

    /** 없는 종류(강아지)를 누르면 아무것도 바뀌지 않아 말풍선은 고양이 위 하트다. */
    @Test
    void ePat4MissingKind() {
        room.pat(PetKind.DOG);
        assertNull(room.line());
        assertEquals(PetKind.CAT, room.talker().getKind());
    }

    /**
     * 방 512x674는 그림 상자 x가 -249다. 10자 이름 인사 말풍선을 보이는 칸 안 10부터 폭 - 10까지로 맞춘다. 프로토타입은 그림 폭 안으로만
     * 맞춰 고양이 쪽 왼쪽 끝이 -7, 강아지 쪽 오른쪽 끝이 551이었다(프로토타입과 일부러 다름).
     */
    @Test
    void eRbub4BubbleInsideVisibleRoom() {
        addDog();
        data.setActiveKind(PetKind.CAT);
        app.change("펫 데려오기", () -> app.sayInRoom("안녕, 나는 가나다라마바사아자차야. 이제 경험치는 내가 받을게!"));
        BufferedImage cat = Snap.paint(room, 512, 674);
        assertEquals(Theme.CARD_TOP.getRGB(), cat.getRGB(12, 473));
        assertTrue(cat.getRGB(5, 473) != Theme.CARD_TOP.getRGB(), "말풍선 왼쪽 밖");
        data.clearPets();
        data.addPet(new PetState(PetKind.CAT, "나비"));
        new PetController(data, app).adopt(PetKind.DOG, "가나다라마바사아자차");
        BufferedImage dog = Snap.paint(room, 512, 674);
        assertEquals(Theme.CARD_TOP.getRGB(), dog.getRGB(500, 479));
        assertTrue(dog.getRGB(505, 479) != Theme.CARD_TOP.getRGB(), "말풍선 오른쪽 밖");
    }

    /** T-FACE-13: 방은 마우스 아래의 펫만 따라보고, 누른 펫은 말 길이(1초) 동안 입을 움직인다. */
    @Test
    void tFace13RoomGazeAndTalk() {
        try (PressClock clock = new PressClock()) {
            data.addPet(new PetState(PetKind.DOG, "바둑이"));
            room.setSize(768, 512);
            int at = IntStream.range(0, 768 * 512).filter(i -> room.petAt(i % 768, i / 768) == PetKind.DOG).findFirst().orElse(0);
            Input.mouse(room, MouseEvent.MOUSE_MOVED, at % 768 + 20, at / 768 + 10);
            assertTrue(room.gazes.get(PetKind.DOG).on());
            assertFalse(room.gazes.get(PetKind.CAT).on());
            room.pat(PetKind.CAT);
            assertTrue(room.talking());
            clock.at(1000);
            assertFalse(room.talking());
        }
    }
}

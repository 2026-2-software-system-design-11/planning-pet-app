package planningpet.common.model;

/** 여러 도메인이 쓰는 글자 규칙(06 16번 "하는 일"의 받침, 조사, 제목 줄임). */
public final class Words {
    private Words() {
    }

    /** 이름 뒤에 붙는 말. 마지막 글자에 받침이 있으면 "이야", 없으면 "야". */
    public static String iya(String name) {
        return hasBatchim(name) ? "이야" : "야";
    }

    /** 마지막 글자를 읽을 때 받침이 있는지. 한글 음절과 숫자(영, 일, 삼, 육, 칠, 팔)만 본다. */
    public static boolean hasBatchim(String word) {
        char last = word.charAt(word.length() - 1);
        if (last >= 0xAC00 && last <= 0xD7A3) {
            return (last - 0xAC00) % 28 != 0;
        }
        return "013678".indexOf(last) >= 0;
    }

    /** 마지막 글자에 받침이 있으면 withBatchim, 없으면 without. */
    public static String josa(String word, String withBatchim, String without) {
        return hasBatchim(word) ? withBatchim : without;
    }

    /** 마지막 글자를 읽을 때 받침이 없거나 ㄹ 받침(일, 칠, 팔도)이면 "로", 아니면 "으로". */
    public static String ro(String word) {
        char last = word.charAt(word.length() - 1);
        return hasBatchim(word) && "178".indexOf(last) < 0 && (last - 0xAC00) % 28 != 8 ? "으로" : "로";
    }

    /** 15자를 넘으면 앞 14자 뒤에 "…". 글자 수는 코드 포인트로 센다(06 읽는 법). */
    public static String shortTitle(String title) {
        if (title.codePointCount(0, title.length()) <= 15) {
            return title;
        }
        return title.substring(0, title.offsetByCodePoints(0, 14)) + "…";
    }
}

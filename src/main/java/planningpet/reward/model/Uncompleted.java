package planningpet.reward.model;

import java.time.LocalDate;

/**
 * 06 22번 uncomplete의 결과. 풀기 전 최신 값의 보상 points와 exp, 끝낸 앱 날짜 doneDay, 경험치를 뺀 펫의 앞뒤 레벨이다. 펫이 없으면 레벨은
 * 0이다(S535).
 */
public record Uncompleted(int points, int exp, LocalDate doneDay, int levelBefore, int levelAfter) {
}

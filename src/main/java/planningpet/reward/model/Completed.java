package planningpet.reward.model;

/** 06 22번 complete의 결과. reward는 받은 보상이고, 다른 실행이 처음부터 시작해 펫이 없으면 null이다(S533). */
public record Completed(RewardResult reward) {
}

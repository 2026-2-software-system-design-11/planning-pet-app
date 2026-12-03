package planningpet.usage.store;

/** 머리에 적을 것 가운데 Main이 아는 것. customFolder는 데이터 폴더를 골라 켰는가이고 자리는 적지 않는다. */
public record RunInfo(String appVersion, String osFamily, String runForm, boolean customFolder) {
}

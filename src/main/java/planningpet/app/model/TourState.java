package planningpet.app.model;

import java.time.LocalDate;

/** 파일에 펫이 있는지와 둘러보기를 시작한 날(06 21번 tour, D-153). */
public record TourState(boolean pets, LocalDate tourDay) {
}

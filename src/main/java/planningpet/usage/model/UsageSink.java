package planningpet.usage.model;

/** 사용 로그 한 줄을 받아 두는 곳(docs/research/usage-log.md 3절). 파일에 쓰는 것은 store 층이 맡는다. */
public interface UsageSink {
    /** 아무 데도 쓰지 않는다. 검사와 로그를 켜지 않은 실행이 쓴다. */
    UsageSink OFF = new UsageSink() {
        @Override
        public void write(String line) {
        }

        @Override
        public void close() {
        }
    };

    /** 이벤트 하나를 JSON 한 줄로 받는다. 오래 걸리지 않고 예외를 던지지 않는다. 못 쓰면 버린다. */
    void write(String line);

    /** 받은 줄을 다 쓸 때까지 잠깐 기다린다. 그 뒤로 오는 줄은 버린다. */
    void close();
}

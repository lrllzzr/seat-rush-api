package com.ticketing.common;

import com.p6spy.engine.spy.P6SpyOptions;
import com.p6spy.engine.spy.appender.MessageFormattingStrategy;
import jakarta.annotation.PostConstruct;
import org.hibernate.engine.jdbc.internal.FormatStyle;
import org.springframework.context.annotation.Configuration;

/** p6spy 로그를 "값이 채워진 SQL" 만 여러 줄로 출력한다. */
@Configuration
public class P6SpySqlFormatter implements MessageFormattingStrategy {

    @PostConstruct
    public void register() {
        P6SpyOptions.getActiveInstance().setLogMessageFormat(P6SpySqlFormatter.class.getName());
    }

    @Override
    public String formatMessage(int connectionId, String now, long elapsed, String category,
                                String prepared, String sql, String url) {
        if (sql == null || sql.isBlank()) {
            return ""; // commit 처럼 SQL 이 없는 이벤트
        }
        return "(" + elapsed + "ms)" + FormatStyle.BASIC.getFormatter().format(sql) + ";";
    }
}

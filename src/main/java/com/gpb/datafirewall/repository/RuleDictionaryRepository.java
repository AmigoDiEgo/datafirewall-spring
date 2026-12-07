package com.gpb.datafirewall.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Универсальные справочники проверок: datafirewall.rule_dictionaries / rule_dictionary_items.
 */
@Repository
public class RuleDictionaryRepository {

    private final JdbcTemplate jdbcTemplate;

    public RuleDictionaryRepository(@Qualifier("jdbcTemplate") JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isActiveDictionary(String code) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM datafirewall.rule_dictionaries
                WHERE code = ? AND is_active
                """,
                Integer.class,
                code
        );
        return count != null && count > 0;
    }

    /**
     * Уникальные активные значения справочника в детерминированном порядке
     * (порядок влияет на хэш правила и перекомпиляцию).
     */
    public List<String> findActiveValues(String dictionaryCode) {
        return jdbcTemplate.queryForList(
                """
                SELECT DISTINCT item_value
                FROM datafirewall.rule_dictionary_items
                WHERE dictionary_code = ? AND is_active
                ORDER BY item_value
                """,
                String.class,
                dictionaryCode
        );
    }

    public Optional<String> findActiveItemValue(String dictionaryCode, String itemKey) {
        return jdbcTemplate.query(
                """
                SELECT item_value
                FROM datafirewall.rule_dictionary_items
                WHERE dictionary_code = ? AND item_key = ? AND is_active
                """,
                rs -> rs.next() ? Optional.of(rs.getString("item_value")) : Optional.empty(),
                dictionaryCode,
                itemKey
        );
    }
}
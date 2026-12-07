package com.gpb.datafirewall.parser;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.gpb.datafirewall.repository.RuleDictionaryRepository;

/**
 * Разворачивает макросы универсальных справочников в SQL-тексте проверки
 * до парсинга и компиляции правила:
 *
 * <ul>
 *    <li>{@code dict_values('CODE')} — список активных значений справочника
 *         (для {@code IN}/{@code NOT IN}); пустой справочник разворачивается в {@code NULL};</li>
 *    <li>{@code dict_value('CODE','KEY')} — одно активное значение по ключу.</li>
 * </ul>
 *
 * Значения подставляются как SQL-строковые литералы ('...', '' — экранирование).
 * Один проход по тексту: подставленные значения повторно не сканируются.
 */
@Component
public class DictionaryMacroExpander {

    private static final Logger log = LoggerFactory.getLogger(DictionaryMacroExpander.class);

    static final String EMPTY_DICTIONARY_PLACEHOLDER = "NULL";

    private static final Pattern MACRO = Pattern.compile(
            "(?i)\\b(dict_values|dict_value)\\s*\\(\\s*'([^']*)'\\s*(,\\s*'([^']*)'\\s*)?\\)");

    private final RuleDictionaryRepository repository;

    public DictionaryMacroExpander(RuleDictionaryRepository repository) {
        this.repository = repository;
    }

    /**
     * @return SQL с развёрнутыми макросами; если макросов нет — исходная строка без изменений.
     * @throws DictionaryResolutionException справочник/элемент не найден или неактивен,
     *                                       либо у макроса неверная арность.
     */
    public String expand(String sql) {
        return expand(sql, new HashMap<>(), null);
    }

    /**
     * Тот же разбор, но с общим кэшем значений справочников: один refresh
     * разворачивает все правила по одному снимку справочников.
     *
     * @param valuesCache сквозной кэш значений для одного прохода обновления кэша
     */
    public String expand(String sql, Map<String, List<String>> valuesCache) {
        return expand(sql, valuesCache, null);
    }

    /**
     * @param ruleId идентификатор правила для INFO-лога; может быть null.
     */
    public String expand(String sql, Map<String, List<String>> valuesCache, Object ruleId) {
        if (sql == null || sql.isBlank() || !MACRO.matcher(sql).find()) {
            return sql;
        }
        Matcher matcher = MACRO.matcher(sql);
        StringBuilder out = new StringBuilder(sql.length());
        Set<String> usedDictionaries = new LinkedHashSet<>();
        int expandedCount = 0;

        while (matcher.find()) {
            String macroName = matcher.group(1).toLowerCase();
            String dictionaryCode = matcher.group(2);
            String itemKey = matcher.group(4);

            String replacement;
            if (macroName.equals("dict_values")) {
                if (itemKey != null) {
                    throw new DictionaryResolutionException(
                            "dict_values accepts one argument: dict_values('" + dictionaryCode + "')");
                }
                replacement = expandValues(dictionaryCode, valuesCache);
            } else {
                if (itemKey == null) {
                    throw new DictionaryResolutionException(
                            "dict_value requires a key: dict_value('" + dictionaryCode + "','KEY')");
                }
                replacement = expandValue(dictionaryCode, itemKey);
            }

            usedDictionaries.add(dictionaryCode);
            expandedCount++;
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);

        log.info("Правило {}: развернуто {} макрос(ов), справочники={}",
                ruleId, expandedCount, usedDictionaries);

        return out.toString();
    }

    private String expandValues(String dictionaryCode, Map<String, List<String>> valuesCache) {
        requireActiveDictionary(dictionaryCode);

        List<String> values = valuesCache.computeIfAbsent(
                dictionaryCode,
                repository::findActiveValues
        );

        if (values.isEmpty()) {
            return EMPTY_DICTIONARY_PLACEHOLDER;
        }

        StringBuilder joined = new StringBuilder();
        for (String value : values) {
            if (joined.length() > 0) {
                joined.append(", ");
            }
            joined.append(quoteLiteral(value));
        }
        return joined.toString();
    }

    private String expandValue(String dictionaryCode, String itemKey) {
        requireActiveDictionary(dictionaryCode);

        return repository.findActiveItemValue(dictionaryCode, itemKey)
                .map(this::quoteLiteral)
                .orElseThrow(() -> new DictionaryResolutionException(
                        "Dictionary item not found or inactive: dict_value('"
                                + dictionaryCode + "','" + itemKey + "')"));
    }

    private void requireActiveDictionary(String dictionaryCode) {
        if (!repository.isActiveDictionary(dictionaryCode)) {
            throw new DictionaryResolutionException(
                    "Dictionary not found or inactive: '" + dictionaryCode + "'");
        }
    }

    private String quoteLiteral(String value) {
        return "'" + value.replace("'", "''") + "'";
    }
}
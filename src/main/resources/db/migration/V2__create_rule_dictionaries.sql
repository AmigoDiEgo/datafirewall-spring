-- Универсальные справочники для использования в тексте проверок:
--   dict_values('CODE')          -> набор значений активного справочника
--   dict_value('CODE','KEY')     -> одно значение справочника по ключу

CREATE TABLE IF NOT EXISTS datafirewall.rule_dictionaries (
                                                              code varchar(100) NOT NULL,
                                                              name varchar(200) NULL,
                                                              is_active boolean NOT NULL DEFAULT true,
                                                              CONSTRAINT rule_dictionaries_pkey PRIMARY KEY (code)
);

CREATE TABLE IF NOT EXISTS datafirewall.rule_dictionary_items (
                                                                  dictionary_code varchar(100) NOT NULL,
                                                                  item_key varchar(200) NOT NULL,
                                                                  item_value varchar(500) NOT NULL,
                                                                  is_active boolean NOT NULL DEFAULT true,
                                                                  CONSTRAINT rule_dictionary_items_pkey PRIMARY KEY (dictionary_code, item_key),
                                                                  CONSTRAINT rule_dictionary_items_dictionary_code_fkey
                                                                      FOREIGN KEY (dictionary_code)
                                                                          REFERENCES datafirewall.rule_dictionaries (code)
);

CREATE INDEX IF NOT EXISTS idx_rule_dictionary_items_dictionary_code
    ON datafirewall.rule_dictionary_items (dictionary_code)
    WHERE is_active;
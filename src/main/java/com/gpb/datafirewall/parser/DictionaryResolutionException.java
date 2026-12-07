package com.gpb.datafirewall.parser;

/**
 * Макрос справочника не может быть развёрнут: справочник или элемент не найден,
 * либо неактивен. Правило с такой ошибкой не компилируется.
 */
public class DictionaryResolutionException extends RuntimeException {

    public DictionaryResolutionException(String message) {
        super(message);
    }
}
package com.javagym.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javagym.backend.exception.CardNotFoundException;
import com.javagym.backend.model.CardDto;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CardService {

  private final ObjectMapper objectMapper;
  private final Map<String, CardDto> cards = new ConcurrentHashMap<>();

  public CardService(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  private CardDto loadCard(String resourcePath) {
    try (InputStream inputStream = new ClassPathResource(resourcePath).getInputStream()) {
      return objectMapper.readValue(inputStream, CardDto.class);
    } catch (IOException e) {
      throw new IllegalStateException("Unable to read card resource: " + resourcePath, e);
    }
  }

  public CardDto getCard(String cardId) {
    return cards.computeIfAbsent(
        cardId,
        id -> {
          try {
            return loadCard("cards/" + id + ".json");
          } catch (IllegalStateException e) {
            throw new CardNotFoundException("Card not found: " + id);
          }
        });
  }
}

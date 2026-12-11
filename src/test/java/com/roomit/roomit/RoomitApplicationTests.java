package com.roomit.roomit;

import org.junit.jupiter.api.Test;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class RoomitApplicationTests {

	@PersistenceContext
	private EntityManager entityManager;

	@Test
	void contextLoads() {
	}

	@Test
	void connectsToPostgres() {
		Number result = (Number) entityManager.createNativeQuery("SELECT 1").getSingleResult();
		assertEquals(1, result.intValue());
	}

}

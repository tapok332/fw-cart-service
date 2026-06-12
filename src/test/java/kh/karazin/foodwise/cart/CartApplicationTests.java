package kh.karazin.foodwise.cart;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class CartApplicationTests {

    @Test
    void mainClassExists() {
        assertDoesNotThrow(() -> Class.forName("kh.karazin.foodwise.cart.CartApplication"));
    }
}

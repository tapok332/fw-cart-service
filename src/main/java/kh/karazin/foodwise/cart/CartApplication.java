package kh.karazin.foodwise.cart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"kh.karazin.foodwise.cart", "kh.karazin.foodwise.common"})
@EntityScan(basePackages = {"kh.karazin.foodwise.cart", "kh.karazin.foodwise.common"})
@EnableJpaRepositories(basePackages = {"kh.karazin.foodwise.cart", "kh.karazin.foodwise.common"})
@EnableScheduling
public class CartApplication {
    public static void main(String[] args) {
        SpringApplication.run(CartApplication.class, args);
    }
}

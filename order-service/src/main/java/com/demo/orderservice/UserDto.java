package com.demo.orderservice;

/** Shape of the response we expect back from user-service. */
public record UserDto(Long id, String name, String email) {
}

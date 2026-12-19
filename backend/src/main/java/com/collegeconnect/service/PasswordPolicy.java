package com.collegeconnect.service;

final class PasswordPolicy {

    private PasswordPolicy() {
    }

    static boolean isStrong(String password) {
        return password.length() >= 12
                && password.chars().anyMatch(Character::isUpperCase)
                && password.chars().anyMatch(Character::isLowerCase)
                && password.chars().anyMatch(Character::isDigit)
                && password.chars().anyMatch(character -> !Character.isLetterOrDigit(character));
    }
}

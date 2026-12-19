package com.drivenow.service;

public class InvalidMileageException extends IllegalArgumentException {
    public InvalidMileageException(String message) { super(message); }
}

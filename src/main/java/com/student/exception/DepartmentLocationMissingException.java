package com.student.exception;

public class DepartmentLocationMissingException extends RuntimeException {
    public DepartmentLocationMissingException(String message) {
        super(message);
    }
}

package com.example.stafflink;

public interface OperationCallback<T> {
    void onComplete(T result, Exception error);
}

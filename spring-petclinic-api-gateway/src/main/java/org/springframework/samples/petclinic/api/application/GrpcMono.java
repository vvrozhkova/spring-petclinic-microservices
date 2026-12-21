package org.springframework.samples.petclinic.api.application;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

final class GrpcMono {

    private GrpcMono() {
    }

    static <T> Mono<T> from(Consumer<StreamObserver<T>> call) {
        return Mono.create(sink -> {
            AtomicBoolean done = new AtomicBoolean();
            call.accept(new StreamObserver<>() {
                @Override
                public void onNext(T value) {
                    if (done.compareAndSet(false, true)) {
                        sink.success(value);
                    }
                }

                @Override
                public void onError(Throwable throwable) {
                    if (done.compareAndSet(false, true)) {
                        sink.error(throwable);
                    }
                }

                @Override
                public void onCompleted() {
                    if (done.compareAndSet(false, true)) {
                        sink.success();
                    }
                }
            });
        });
    }

    static boolean isNotFound(Throwable throwable) {
        return throwable instanceof StatusRuntimeException statusException
            && statusException.getStatus().getCode() == Status.Code.NOT_FOUND;
    }
}

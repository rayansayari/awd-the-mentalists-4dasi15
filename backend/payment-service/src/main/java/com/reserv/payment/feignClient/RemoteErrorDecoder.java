package com.reserv.payment.feignClient;

import com.reserv.payment.exception.RemoteResourceNotFoundException;
import com.reserv.payment.exception.RemoteServiceUnavailableException;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class RemoteErrorDecoder implements ErrorDecoder {

    private static final Logger log = LoggerFactory.getLogger(RemoteErrorDecoder.class);
    private final ErrorDecoder defaultDecoder = new ErrorDecoder.Default();

    @Override
    public Exception decode(String methodKey, Response response) {
        Exception original = defaultDecoder.decode(methodKey, response);
        int status = response.status();
        log.warn("ErrorDecoder : {} a répondu HTTP {}", methodKey, status);

        if (status == 404) {
            return new RemoteResourceNotFoundException(
                    "Ressource distante introuvable (" + methodKey + ")", original);
        }
        if (status >= 500) {
            return new RemoteServiceUnavailableException(
                    "Erreur du service distant " + status + " (" + methodKey + ")", original);
        }
        return original;
    }
}
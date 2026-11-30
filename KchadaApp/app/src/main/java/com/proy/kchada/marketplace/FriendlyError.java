
package com.proy.kchada.marketplace;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

import retrofit2.Response;

public final class FriendlyError {

    private FriendlyError() {
    }

    public static String fromResponse(Response<?> response) {

        int code = response.code();

        if (code == 400 || code == 422) {
            return "Revisa los datos del formulario e inténtalo nuevamente.";
        }

        if (code == 401) {
            return "Tu sesión ha terminado. Inicia sesión nuevamente.";
        }

        if (code == 403) {
            return "No tienes permiso para realizar esta acción.";
        }

        if (code == 404) {
            return "El contenido que buscas ya no está disponible.";
        }

        if (code == 409) {
            return "La información cambió. Actualiza e inténtalo nuevamente.";
        }

        if (code == 413) {
            return "El contenido supera el tamaño permitido.";
        }

        if (code == 429) {
            return "Has realizado muchas solicitudes. Inténtalo más tarde.";
        }

        if (code >= 500) {
            return "El servicio no está disponible por el momento. Inténtalo nuevamente.";
        }

        return "No pudimos completar la operación. Inténtalo nuevamente.";
    }

    public static String fromThrowable(Throwable error) {

        if (error instanceof UnknownHostException) {
            return "No pudimos conectarnos. Comprueba tu conexión a internet.";
        }

        if (error instanceof SocketTimeoutException) {
            return "La conexión está tardando demasiado. Inténtalo nuevamente.";
        }

        if (error instanceof IOException) {
            return "No pudimos comunicarnos con el servicio. Revisa tu conexión.";
        }

        return "Ocurrió un inconveniente. Inténtalo nuevamente.";
    }
}

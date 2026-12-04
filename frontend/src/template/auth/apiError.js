/**
 * Message to show for a failed API request.
 *
 * The backend answers every error with the same body ({ status, error, message,
 * fieldErrors }): its message is already translated (Accept-Language), and
 * fieldErrors lists the invalid fields of a validation error.
 *
 * @param {Error} error the axios error
 * @param {string} fallback translated message to use when the backend gave none
 *        (network error, backend unreachable)
 * @returns {string} the message to show
 */
export const apiErrorMessage = (error, fallback) => {
    const data = error?.response?.data;
    let message = data?.message || fallback;
    if (data?.fieldErrors) {
        message += ": " + Object.entries(data.fieldErrors)
            .map(([field, fieldError]) => `${field} ${fieldError}`)
            .join(", ");
    }
    return message;
};

/**
 * Logs a failed API request to the console.
 *
 * Never log the axios error itself: its config holds the request sent,
 * including its body (passwords at login, password change or user creation)
 * and its Authorization header. Only the response status and body (the
 * backend's error) or the error message are logged.
 *
 * @param {string} context what failed, e.g. "User save failed:"
 * @param {Error} error the axios error
 */
export const logApiError = (context, error) => {
    const status = error?.response?.status;
    const details = error?.response?.data ?? error?.message;
    if (status) {
        console.error(context, status, details);
    } else {
        console.error(context, details);
    }
};

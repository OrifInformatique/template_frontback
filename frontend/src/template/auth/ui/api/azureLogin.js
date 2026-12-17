import useAuthStore from '../../authStore';
import api from '../../apiClient';
import { logApiError } from '../../apiError';

const BACKEND_API_URL = process.env.BACKEND_API_URL;
const AZURE_CALLBACK_PATH = '/azure';

const handleOAuth2Login = () => {
    const redirectUrl = `${window.location.origin}${AZURE_CALLBACK_PATH}`;
    const loginUrl = new URL('/oauth2/login/azure', BACKEND_API_URL);
    loginUrl.searchParams.set('redirectUrl', redirectUrl);
    window.location.assign(loginUrl.toString());
};

// Exchanges in progress, by code: a code can only be exchanged once, and
// React's StrictMode runs the callback's effect twice in development
const pendingExchanges = new Map();

const getAccessToken = (code, userId) => {
    if (!pendingExchanges.has(code)) {
        pendingExchanges.set(code, exchangeCode(code, userId));
    }
    return pendingExchanges.get(code);
};

const exchangeCode = async (code, userId) => {
    try {
        // One-time code received from the backend in the callback URL, after
        // the Azure login: exchanged for the user and its tokens
        const response = await api.post('/oauth2/token', { code, userId: Number(userId) }, {
            baseURL: BACKEND_API_URL || undefined,
        });
        const data = response?.data || {};
        const accessToken = data.accessToken || data.token;
        const user = data.user || (data.id ? data : null);

        if (accessToken) {
            const store = useAuthStore.getState();
            store.setAccessToken(accessToken);
            if (user) store.setUser(user);
            return accessToken;
        }
        return null;
    } catch (error) {
        logApiError('Error fetching access token:', error);
        return null;
    }
};

export { handleOAuth2Login, getAccessToken };
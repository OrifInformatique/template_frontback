import React, { useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

import useAuthStore from '../../authStore';
import { getAccessToken } from '../api/azureLogin';

const AzureCallback = () => {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const code = searchParams.get('code');
    const userId = searchParams.get('userId');
    const clearAuth = useAuthStore((state) => state.clearAuth);

    useEffect(() => {
        let cancelled = false;

        const completeAzureLogin = async () => {
            const token = code && userId ? await getAccessToken(code, userId) : null;

            if (cancelled) return;

            if (token) {
                localStorage.setItem('loginType', 'azure');
                navigate('/', { replace: true });
                return;
            }

            localStorage.removeItem('loginType');
            clearAuth();
            navigate('/login', { replace: true });
        };

        completeAzureLogin();

        return () => {
            cancelled = true;
        };
    }, [clearAuth, code, navigate, userId]);

    return null;
};

export default AzureCallback;

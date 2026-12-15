import dotenv from 'dotenv';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import webpack from 'webpack';

import HtmlWebpackPlugin from 'html-webpack-plugin';
import CopyPlugin from 'copy-webpack-plugin';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

// Load .env into process.env (variables already set in the shell, e.g. in a
// CI or on the build server, take precedence)
dotenv.config({ quiet: true });

const APP_ROOT = process.env.APP_ROOT || '/';
const BACKEND_API_URL = process.env.BACKEND_API_URL || '';

export default (env, argv) => {
    const mode = argv.mode || 'development';

    // A production bundle without the backend URL would call its own origin:
    // fail the build instead of deploying it
    if (mode === 'production' && !BACKEND_API_URL) {
        throw new Error('BACKEND_API_URL must be set (in .env or the environment) to build for production');
    }

    return {
        mode,
        entry: path.resolve(__dirname, 'src/index.js'),
        output: {
            path: path.resolve(__dirname, 'dist'),
            filename: '[fullhash].bundle.js',
            publicPath: APP_ROOT,
            clean: true,
        },
        target: 'web',
        devServer: {
            port: process.env.PORT || '4000',
            static: {
                directory: path.join(__dirname, 'public'),
            },
            open: true,
            hot: true,
            liveReload: true,
            historyApiFallback: true,
            proxy: [
                {
                    pathFilter: ['/auth', '/oauth2', '/users', '/items', '/roles'],
                    target: process.env.BACKEND_API_URL || "http://localhost:8081",
                    changeOrigin: true,
                    secure: false,
                },
            ],
        },
        resolve: {
            extensions: ['.js', '.jsx', '.json'],
        },
        module: {
            rules: [
                {
                    test: /\.(js|jsx)$/,
                    exclude: /node_modules/,
                    // Babel 8 picks the JSX runtime from its env (NODE_ENV,
                    // "development" by default): align it with the webpack
                    // mode, or a production bundle calls the missing jsxDEV
                    use: { loader: 'babel-loader', options: { envName: mode } },
                    // Required with "type": "module": allow extensionless imports in src/
                    resolve: { fullySpecified: false },
                },
                {
                    test: /\.(css|pcss)$/i,
                    use: ['style-loader', 'css-loader', 'postcss-loader'],
                },
            ],
        },
        plugins: [
            new HtmlWebpackPlugin({
                template: path.join(__dirname, 'src', 'index.tmpl.html'),
            }),
            // Only these variables go into the bundle, which is public: never
            // inject the whole environment (or .env), it could hold secrets
            new webpack.DefinePlugin({
                'process.env.APP_ROOT': JSON.stringify(APP_ROOT),
                'process.env.BACKEND_API_URL': JSON.stringify(BACKEND_API_URL),
            }),
            new CopyPlugin({
                patterns: ['public'],
            }),
        ],
    };
};

# React template
Template to start developing a new React frontend using Tailwind, built with Webpack.

## Getting Started
These instructions will get you a copy of the project up and running on your local machine for development and testing purposes.

1. Clone the project as explained in the [root's README](https://github.com/OrifInformatique/template_frontback/blob/master/backend/README.md).
2. Execute `npm install`.
3. Copy-paste the `.env-template` file and rename it `.env`.
4. In this file, check the `APP_ROOT` variable with the path to the project root. You can edit it if needed.

For local dev and test environments it generally works whit this value :
```env
APP_ROOT=/
```

5. Execute `npm run serve`.
6. This page will open in your browser : [http://localhost:4000](http://localhost:4000).

_Here, `4000` is the port specified in the `.env` file. If you changed it, also change it in the URL._

## Production build

1. Set `BACKEND_API_URL` to the URL of the production backend, in `.env` or as an environment variable of the build (which takes precedence), e.g. `BACKEND_API_URL=https://my-api.example.ch npm run build`. The build fails if it is missing. Also set `APP_ROOT` if the app is not served from the root of its domain.
2. Run `npm run build`.
3. Deploy the content of the `dist` folder. On Apache, its `.htaccess` sends every route to `index.html`.

Only `APP_ROOT` and `BACKEND_API_URL` are compiled into the bundle, which anyone can read: never put a secret in them. The backend must allow the frontend's URL in its `CORS_ALLOWED_ORIGINS`.

# You're done !

You can start coding in the `/src` folder !

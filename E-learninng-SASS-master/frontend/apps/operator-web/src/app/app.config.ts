import {
  ApplicationConfig,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideApiClient } from '@frontend/api-client';
import { provideAuthSession } from '@frontend/auth';
import { provideRouter } from '@angular/router';
import { OPERATOR_WEB_API } from './app.api';
import { OPERATOR_WEB_AUTH } from './app.auth';
import { appRoutes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideApiClient(OPERATOR_WEB_API),
    provideAuthSession(OPERATOR_WEB_AUTH),
    provideRouter(appRoutes),
  ],
};

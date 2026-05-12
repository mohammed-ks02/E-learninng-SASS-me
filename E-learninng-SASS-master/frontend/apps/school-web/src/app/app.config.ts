import {
  ApplicationConfig,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideApiClient } from '@frontend/api-client';
import { provideAuthSession } from '@frontend/auth';
import { provideRouter } from '@angular/router';
import { appRoutes } from './app.routes';
import {
  provideClientHydration,
  withEventReplay,
} from '@angular/platform-browser';
import { SCHOOL_WEB_API } from './app.api';
import { SCHOOL_WEB_AUTH } from './app.auth';

export const appConfig: ApplicationConfig = {
  providers: [
    provideClientHydration(withEventReplay()),
    provideBrowserGlobalErrorListeners(),
    provideApiClient(SCHOOL_WEB_API),
    provideAuthSession(SCHOOL_WEB_AUTH),
    provideRouter(appRoutes),
  ],
};

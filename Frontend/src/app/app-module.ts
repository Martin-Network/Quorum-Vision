import { NgModule, provideBrowserGlobalErrorListeners } from '@angular/core';
import { BrowserModule } from '@angular/platform-browser';
import { FormsModule } from '@angular/forms';
import { HTTP_INTERCEPTORS } from '@angular/common/http';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';

import { AppRoutingModule } from './app-routing-module';
import { App } from './app';
import { Header } from './components/header/header';
import { Home } from './components/home/home';
import { ImageGallery } from './components/image-gallery/image-gallery';
import { AdminDashboard } from './components/admin-dashboard/admin-dashboard';
import { ImageViewComponent } from './components/image-view.component/image-view.component';
import { RoleHeaderInterceptor } from './role.interceptor';

@NgModule({
  declarations: [
    App,
    Header,
    Home,
    ImageGallery,
    AdminDashboard,
    ImageViewComponent
  ],
  imports: [
    BrowserModule,
    AppRoutingModule,
    FormsModule
  ],
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withInterceptorsFromDi()),
    { provide: HTTP_INTERCEPTORS, useClass: RoleHeaderInterceptor, multi: true },
  ],
  bootstrap: [App]
})
export class AppModule {}

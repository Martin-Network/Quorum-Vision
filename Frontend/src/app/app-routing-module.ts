import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import {Home} from './components/home/home';
import {ImageGallery} from './components/image-gallery/image-gallery';
import {AdminDashboard} from "./components/admin-dashboard/admin-dashboard";
import {ImageViewComponent} from "./components/image-view.component/image-view.component";

const routes: Routes = [
  { path: '', component: Home },
  { path: 'images', component: ImageGallery },
    {path: 'admin', component: AdminDashboard },
    { path: 'image-detail/:id', component: ImageViewComponent }
];
@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule { }

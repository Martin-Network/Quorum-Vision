import { Injectable } from '@angular/core';
import { HttpInterceptor, HttpRequest, HttpHandler, HttpEvent } from '@angular/common/http';
import { Observable } from 'rxjs';
import {RoleService} from "./services/role.service";

@Injectable()
export class RoleHeaderInterceptor implements HttpInterceptor {
    constructor(private roleService: RoleService) {}

    intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
        const role = this.roleService.getCurrentRole() ?? 'USER';

        const cloned = req.clone({
            setHeaders: {
                'X-ROLE': String(role)
            }
        });

        return next.handle(cloned);
    }
}
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import {environment} from '../environments/environment';
import {ImageListDto} from '../dtos/ImageListDto';
import {LabelUpdateDto} from '../dtos/LabelUpdateDto';
import { ImageMetadataDto } from "../dtos/ImageMetadataDto";

@Injectable({
  providedIn: 'root'
})
export class ImageService {

    private readonly storageBaseUrl = `${environment.storageQueryApiBaseUrl}`;


    constructor(private http: HttpClient) {}

    getImages(page: number, size: number, status: string): Observable<ImageListDto> {
        const params = {
            page: page.toString(),
            size: size.toString(),
            status
        };
        return this.http.get<ImageListDto>(`${this.storageBaseUrl}/images_list`, { params });
    }

    getImage(id: string): Observable<Blob> {
        return this.http.get(`${this.storageBaseUrl}/images/${encodeURIComponent(id)}`, {
            responseType: 'blob',
        });
    }

    getThumbnail(id: string): Observable<Blob> {
        return this.http.get(`${this.storageBaseUrl}/images/${encodeURIComponent(id)}/thumbnail`, {
            responseType: 'blob',
        });
    }

  updateLabel(imageId: string, label: string): Observable<void> {
    const body: LabelUpdateDto = { label };
    return this.http.put<void>(`${this.storageBaseUrl}/images/${imageId}/label`, body);
  }

    getMetadata(imageId: string): Observable<ImageMetadataDto> {
        return this.http.get<ImageMetadataDto>(`${this.storageBaseUrl}/images/${imageId}/metadata`);
    }
}

import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../environments/environment';

export interface QuorumConfigDto {
    quorumSizeR: number;
    bucketCapacity: number;
}

export interface BucketDto {
    name: string;
}

export interface BucketItemDto {
    imageId: string;
    hash: string;
    imageBytes: any;
}

@Injectable({ providedIn: 'root' })
export class AdminService {

    private readonly quorumBaseUrl = environment.storageQueryApiBaseUrl;

    constructor(private http: HttpClient) {}

    getQuorumSize(): Observable<number> {
        return this.http.get<number>(`${this.quorumBaseUrl}/config/quorumSize`);
    }

    getBucketCapacity(): Observable<number> {
        return this.http.get<number>(`${this.quorumBaseUrl}/config/bucketCapacity`);
    }

    setQuorumSize(r: number): Observable<void> {
        const clamped = Math.min(5, Math.max(2, Math.trunc(r)));
        const params = new HttpParams().set('quorumSize', String(clamped));

        return this.http.put<void>(`${this.quorumBaseUrl}/config/quorumSize`, null, { params });
    }

    setBucketCapacity(numberOfImages: number): Observable<void> {
        const clamped = Math.max(1, Math.trunc(numberOfImages));
        const params = new HttpParams().set('numberOfImages', String(clamped));

        return this.http.put<void>(`${this.quorumBaseUrl}/config/bucketCapacity`, null, { params });
    }

    listBuckets(): Observable<BucketDto[]> {
        return this.http.get<BucketDto[]>(`${this.quorumBaseUrl}/buckets`);
    }

    getBucket(bucketId: string): Observable<BucketItemDto[]> {
        return this.http.get<BucketItemDto[]>(
            `${this.quorumBaseUrl}/buckets/${encodeURIComponent(bucketId)}`
        );
    }

    getImageReplicas(imageId: string): Observable<BucketDto[]> {
        return this.http.get<BucketDto[]>(
            `${this.quorumBaseUrl}/buckets/replicas/${encodeURIComponent(imageId)}`
        );
    }
}
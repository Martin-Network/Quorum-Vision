import {ChangeDetectorRef, Component, OnDestroy, OnInit} from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { Subject, takeUntil } from 'rxjs';
import { ImageService } from '../../services/image.service';

@Component({
    selector: 'app-image-view.component',
    standalone: false,
    templateUrl: './image-view.component.html',
    styleUrl: './image-view.component.scss',
})
export class ImageViewComponent implements OnInit, OnDestroy {
    private destroy$ = new Subject<void>();

    imageId!: string;

    loading = false;
    error: string | null = null;

    imageUrl: string | null = null; // ObjectURL

    constructor(
        private route: ActivatedRoute,
        private imageService: ImageService,
        private cdr: ChangeDetectorRef

    ) {}

    ngOnInit(): void {
        this.route.paramMap
            .pipe(takeUntil(this.destroy$))
            .subscribe(pm => {
                const id = pm.get('id');
                if (!id) return;
                this.imageId = id;
                this.loadImage();
            });
    }

    ngOnDestroy(): void {
        this.cleanupObjectUrl();
        this.destroy$.next();
        this.destroy$.complete();
    }

    private cleanupObjectUrl(): void {
        if (this.imageUrl) {
            URL.revokeObjectURL(this.imageUrl);
            this.imageUrl = null;
        }
    }

    loadImage(): void {
        this.loading = true;
        this.error = null;
        this.cleanupObjectUrl();

        this.imageService.getImage(this.imageId)
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: (blob: Blob) => {
                    this.imageUrl = URL.createObjectURL(blob);
                    this.loading = false;
                    this.cdr.detectChanges();
                },
                error: (e) => {
                    console.error(e);
                    this.error = 'Could not load image';
                    this.loading = false;
                    this.cdr.detectChanges();
                }
            });
    }
}
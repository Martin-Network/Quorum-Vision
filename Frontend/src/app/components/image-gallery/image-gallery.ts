import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { Subject, takeUntil } from 'rxjs';
import { ImageService } from '../../services/image.service';
import { RoleService, UserRole } from '../../services/role.service';
import { ImageDetailsDto } from '../../dtos/ImageDetailsDto';
import {ImageListDto} from "../../dtos/ImageListDto";
import {Router} from "@angular/router";

@Component({
    selector: 'app-image-gallery',
    standalone: false,
    templateUrl: './image-gallery.html',
    styleUrl: './image-gallery.scss',
})
export class ImageGallery implements OnInit, OnDestroy {

    private destroy$ = new Subject<void>();

    images: ImageDetailsDto[] = [];
    currentRole: UserRole | null = null;

    loading = false;
    error: string | null = null;

    constructor(
        private api: ImageService,
        private roleService: RoleService,
        private router: Router,
        private cdr: ChangeDetectorRef
    ) {}

    ngOnInit(): void {
        // Subscribe to role changes
        this.roleService.role$
            .pipe(takeUntil(this.destroy$))
            .subscribe(role => {
                this.currentRole = role;
            });

        this.load();
    }

    ngOnDestroy(): void {
        this.revokeAllThumbs();
        this.destroy$.next();
        this.destroy$.complete();
    }

    get isAdmin(): boolean {
        return this.currentRole === 'ADMIN';
    }

    private get statusFilter(): string {
        return this.isAdmin ? 'ALL' : 'READY';
    }

    imageList: ImageListDto | null = null;
    editingLabel: Record<string, string> = {};
    savingLabelFor: string | null = null;

    // Pagination
    currentPage = 0;
    pageSize = 20;

    get totalPages(): number {
        if (!this.imageList || this.pageSize === 0) return 0;
        return Math.ceil(this.imageList.total / this.pageSize);
    }

    get canGoToPreviousPage(): boolean {
        return this.currentPage > 0;
    }

    get canGoToNextPage(): boolean {
        return this.currentPage < this.totalPages - 1;
    }

    load(page: number = this.currentPage): void {
        // Reset state
        this.loading = true;
        this.error = null;
        this.imageList = null;
        this.currentPage = page;
        
        this.revokeAllThumbs();

        const status = this.isAdmin ? 'ALL' : 'READY';

        this.api.getImages(page, this.pageSize, status)
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: (result) => {
                    this.imageList = result;
                    this.loading = false;
                    this.cdr.detectChanges();
                    // Load thumbnails for all READY images
                    this.loadThumbnailsForCurrentPage();
                },
                error: () => {
                    this.error = 'Could not load images';
                    this.loading = false;
                    this.cdr.detectChanges();
                }
            });
    }

    goToPage(page: number): void {
        if (page >= 0 && page < this.totalPages) {
            this.load(page);
        }
    }

    goToPreviousPage(): void {
        if (this.canGoToPreviousPage) {
            this.goToPage(this.currentPage - 1);
        }
    }

    goToNextPage(): void {
        if (this.canGoToNextPage) {
            this.goToPage(this.currentPage + 1);
        }
    }

    private loadThumbnailsForCurrentPage(): void {
        if (!this.imageList) return;
        
        // Load thumbnails for all READY images on the current page
        for (const image of this.imageList.items) {
            if (image.status === 'READY') {
                this.ensureThumbnail(image.id);
            }
        }
    }

    startEditing(image: ImageDetailsDto): void {
        this.editingLabel[image.id] = image.label;
    }

    cancelEditing(imageId: string): void {
        delete this.editingLabel[imageId];
    }

    saveLabel(image: ImageDetailsDto): void {
        const newLabel = this.editingLabel[image.id];
        if (!newLabel || newLabel === image.label) {
            return;
        }

        this.savingLabelFor = image.id;
        this.error = null;

        this.api.updateLabel(image.id, newLabel)
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: () => {
                    image.label = newLabel;
                    delete this.editingLabel[image.id];
                    this.savingLabelFor = null;
                    this.cdr.detectChanges(); // Force change detection after label update
                },
                error: () => {
                    this.error = 'Failed to update label';
                    this.savingLabelFor = null;
                    this.cdr.detectChanges();
                }
            });
    }

    openImage(imageId: string): void {
        this.router.navigate(['/image-detail', imageId]);
    }

    thumbUrl: Record<string, string> = {};
    thumbLoading = new Set<string>();

    private revokeAllThumbs(): void {
        for (const k of Object.keys(this.thumbUrl)) {
            URL.revokeObjectURL(this.thumbUrl[k]);
        }
        this.thumbUrl = {};
        this.thumbLoading.clear();
    }

    ensureThumbnail(imageId: string): void {
        if (this.thumbUrl[imageId]) return;
        if (this.thumbLoading.has(imageId)) return;

        this.thumbLoading.add(imageId);
        this.cdr.detectChanges(); // Update UI to show Loading

        this.api.getThumbnail(imageId)
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: (blob: Blob) => {
                    const objectUrl = URL.createObjectURL(blob);
                    this.thumbUrl = { ...this.thumbUrl, [imageId]: objectUrl };
                    this.thumbLoading.delete(imageId);
                    this.cdr.detectChanges(); // Force change detection after thumbnail is loaded
                },
                error: (e) => {
                    console.error('Error loading thumbnail for', imageId, e);
                    this.thumbLoading.delete(imageId);
                    this.cdr.detectChanges(); // Update UI to remove loading state
                }
            });
    }
}
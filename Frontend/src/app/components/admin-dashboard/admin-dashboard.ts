import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { Subject, takeUntil } from 'rxjs';
import { RoleService, UserRole } from '../../services/role.service';
import { AdminService, BucketDto, BucketItemDto } from '../../services/admin.service';

@Component({
    selector: 'app-admin-dashboard',
    standalone: false,
    templateUrl: './admin-dashboard.html',
    styleUrls: ['./admin-dashboard.scss'],
})
export class AdminDashboard implements OnInit, OnDestroy {

    private destroy$ = new Subject<void>();

    role: UserRole | null = null;

    loading = false;
    error: string | null = null;
    success: string | null = null;

    // PUT QUORUM SIZE (r) + PUT BUCKET CAPACITY
    quorumSizeR = 2;
    bucketCapacity = 50;

    // GET LIST BUCKETS
    buckets: BucketDto[] = [];

    // GET BUCKET
    selectedBucketId: string | null = null;
    bucketItems: BucketItemDto[] = [];

    // GET IMAGE REPLICAS
    replicaImageId = '';
    replicas: BucketDto[] = [];

    // Thumbnail URLs for bucket items
    bucketThumbUrls: Record<string, string> = {};

    constructor(
        private roleService: RoleService,
        private adminApi: AdminService,
        private cdr: ChangeDetectorRef
    ) {}

    ngOnInit(): void {
        this.roleService.role$
            .pipe(takeUntil(this.destroy$))
            .subscribe(r => {
                this.role = r as UserRole;
                // Load data when role is available and user is admin
                if (this.isAdmin) {
                    this.loadQuorumSize();
                    this.loadBucketCapacity();
                    this.loadBuckets();
                }
            });
    }

    loadQuorumSize(preserveMessages: boolean = false): void {
        this.setBusy(true);
        if (!preserveMessages) {
            this.error = null;
            this.success = null;
        }

        this.adminApi.getQuorumSize()
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: (r: number) => {
                    this.quorumSizeR = r;
                    this.setBusy(false);
                    this.cdr.detectChanges();
                },
                error: (e) => {
                    console.error(e);
                    if (!preserveMessages) {
                        this.error = 'Could not load quorum size';
                    }
                    this.setBusy(false);
                    this.cdr.detectChanges();
                }
            });
    }

    loadBucketCapacity(preserveMessages: boolean = false): void {
        this.setBusy(true);
        if (!preserveMessages) {
            this.error = null;
            this.success = null;
        }

        this.adminApi.getBucketCapacity()
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: (cap: number) => {
                    this.bucketCapacity = cap;
                    this.setBusy(false);
                    this.cdr.detectChanges();
                },
                error: (e) => {
                    console.error(e);
                    if (!preserveMessages) {
                        this.error = 'Could not load bucket capacity';
                    }
                    this.setBusy(false);
                    this.cdr.detectChanges();
                }
            });
    }
    get isAdmin(): boolean {
        return this.role === 'ADMIN';
    }

    get computedN(): number {
        // N = 2r - 1
        return 2 * this.quorumSizeR - 1;
    }

    private setBusy(on: boolean): void {
        this.loading = on;
    }

    saveQuorumSize(): void {
        this.error = null;
        this.success = null;

        if (this.quorumSizeR < 2) this.quorumSizeR = 2;
        if (this.quorumSizeR > 5) this.quorumSizeR = 5;

        this.setBusy(true);
        this.cdr.detectChanges();

        this.adminApi.setQuorumSize(this.quorumSizeR)
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: () => {
                    this.success = 'Quorum size updated successfully';
                    this.setBusy(false);
                    this.cdr.detectChanges();
                    // Reload to ensure we have the latest value (preserve success message)
                    this.loadQuorumSize(true);
                    this.loadBuckets();
                },
                error: (e) => {
                    console.error(e);
                    const errorMessage = e?.error?.message || e?.message || 'Could not update quorum size';
                    this.error = `Failed to update quorum size: ${errorMessage}`;
                    this.setBusy(false);
                    this.cdr.detectChanges();
                    // Reload the actual quorum size to show current value (preserve error message)
                    this.loadQuorumSize(true);
                }
            });
    }

    saveBucketCapacity(): void {
        this.error = null;
        this.success = null;

        if (this.bucketCapacity < 1) this.bucketCapacity = 1;

        this.setBusy(true);
        this.cdr.detectChanges();

        this.adminApi.setBucketCapacity(this.bucketCapacity)
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: () => {
                    this.success = 'Bucket capacity updated successfully';
                    this.setBusy(false);
                    this.cdr.detectChanges();
                    // Reload to ensure we have the latest value (preserve success message)
                    this.loadBucketCapacity(true);
                    this.loadBuckets();
                },
                error: (e) => {
                    console.error(e);
                    const errorMessage = e?.error?.message || e?.message || 'Could not update bucket capacity';
                    this.error = `Failed to update bucket capacity: ${errorMessage}`;
                    this.setBusy(false);
                    this.cdr.detectChanges();
                    // Reload the actual bucket capacity to show current value (preserve error message)
                    this.loadBucketCapacity(true);
                }
            });
    }

    loadBuckets(): void {
        this.setBusy(true);
        this.error = null;
        this.success = null;

        this.adminApi.listBuckets()
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: (b: BucketDto[]) => {
                    this.buckets = b;
                    this.setBusy(false);
                    this.cdr.detectChanges();
                },
                error: (e) => {
                    console.error(e);
                    this.error = 'Could not load buckets';
                    this.setBusy(false);
                    this.cdr.detectChanges();
                }
            });
    }

    openBucket(bucketId: string): void {
        this.selectedBucketId = bucketId;
        this.bucketItems = [];
        this.replicas = [];
        this.refreshBucketContent();
    }

    refreshBucketContent(): void {
        if (!this.selectedBucketId) return;

        this.setBusy(true);
        this.error = null;
        this.success = null;
        
        // Clear old thumbnail URLs
        this.revokeBucketThumbUrls();

        this.adminApi.getBucket(this.selectedBucketId)
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: (value: BucketItemDto[]) => {
                    this.bucketItems = value;
                    this.setBusy(false);
                    // Convert imageBytes to URLs for display
                    this.processBucketThumbnails();
                    this.cdr.detectChanges();
                },
                error: (e) => {
                    console.error(e);
                    this.error = 'Could not load bucket content';
                    this.setBusy(false);
                    this.cdr.detectChanges();
                }
            });
    }

    private processBucketThumbnails(): void {
        for (const item of this.bucketItems) {
            if (item.imageBytes && !this.bucketThumbUrls[item.imageId]) {
                if (typeof item.imageBytes === 'string') {
                    if (item.imageBytes.startsWith('data:')) {
                        this.bucketThumbUrls[item.imageId] = item.imageBytes;
                    } else {
                        this.bucketThumbUrls[item.imageId] = `data:image/jpeg;base64,${item.imageBytes}`;
                    }
                } else if (item.imageBytes instanceof Blob) {
                    this.bucketThumbUrls[item.imageId] = URL.createObjectURL(item.imageBytes);
                } else if (item.imageBytes && typeof item.imageBytes === 'object') {
                    try {
                        const blob = new Blob([item.imageBytes], { type: 'image/jpeg' });
                        this.bucketThumbUrls[item.imageId] = URL.createObjectURL(blob);
                    } catch (e) {
                        console.warn('Could not process thumbnail for', item.imageId, e);
                    }
                }
            }
        }
    }

    getThumbnailUrl(item: BucketItemDto): string | null {
        return this.bucketThumbUrls[item.imageId] || null;
    }

    private revokeBucketThumbUrls(): void {
        for (const url of Object.values(this.bucketThumbUrls)) {
            if (url && url.startsWith('blob:')) {
                URL.revokeObjectURL(url);
            }
        }
        this.bucketThumbUrls = {};
    }

    ngOnDestroy(): void {
        this.revokeBucketThumbUrls();
        this.destroy$.next();
        this.destroy$.complete();
    }

    loadReplicas(): void {
        const id = (this.replicaImageId || '').trim();
        if (!id) {
            this.error = 'Please enter an Image ID';
            return;
        }

        this.setBusy(true);
        this.error = null;
        this.success = null;
        this.replicas = [];
        this.cdr.detectChanges(); // Update UI to show loading state

        this.adminApi.getImageReplicas(id)
            .pipe(takeUntil(this.destroy$))
            .subscribe({
                next: (replicas: BucketDto[]) => {
                    this.replicas = replicas || [];
                    this.setBusy(false);
                    if (this.replicas.length === 0) {
                        this.success = 'No replicas found for this image ID';
                    }
                    this.cdr.detectChanges(); // Force change detection after loading
                },
                error: (e) => {
                    console.error('Error loading replicas:', e);
                    this.error = 'Could not load replicas. The image may not exist or there was a server error.';
                    this.replicas = [];
                    this.setBusy(false);
                    this.cdr.detectChanges(); // Force change detection on error
                }
            });
    }
}
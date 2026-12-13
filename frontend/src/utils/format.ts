// Reuse the browser's locale settings, with a readable date and short time.
const dateTimeFormat = new Intl.DateTimeFormat(undefined, {  
    dateStyle: 'medium',
    timeStyle: 'short',
})

export function formatDateTime(iso: string): string {  
    // Parse the ISO date string before formatting it for display.
    const date = new Date(iso)

    // Keep the original value when it cannot be parsed as a valid date.
    return Number.isNaN(date.getTime()) ? iso: dateTimeFormat.format(date)
}

export function formatFileSize(bytes: number):string {  
    if(bytes < 1024) return `${bytes} B`
    if(bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}
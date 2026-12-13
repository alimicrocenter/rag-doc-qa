import type { DocumentResponse } from '../api/types'
import { formatDateTime } from '../utils/format'
import StatusBadge from './StatusBadge'

type DocumentsTableProps = {
  documents: DocumentResponse[]
}

export default function DocumentsTable({ documents }: DocumentsTableProps) {
  return (
    <div className="mt-6 overflow-x-auto rounded-lg border border-gray-200 bg-white">
      <table className="w-full text-left text-sm">
        <thead className="border-b border-gray-200 bg-gray-50 text-xs uppercase tracking-wide text-gray-500">
          <tr>
            <th scope="col" className="px-4 py-3 font-medium">Name</th>
            <th scope="col" className="px-4 py-3 font-medium">Status</th>
            <th scope="col" className="px-4 py-3 text-right font-medium">Pages</th>
            <th scope="col" className="px-4 py-3 font-medium">Uploaded</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100">
          {documents.map((doc) => (
            <tr key={doc.id} className="align-top hover:bg-gray-50">
              <td className="px-4 py-3">
                <div className="max-w-xs">
                  <p className="truncate font-medium text-gray-900" title={doc.filename}>
                    {doc.filename}
                  </p>
                  {doc.status === 'FAILED' && doc.errorMessage && (
                    <p className="mt-1 text-xs text-red-700">{doc.errorMessage}</p>
                  )}
                </div>
              </td>
              <td className="px-4 py-3">
                <StatusBadge status={doc.status} />
              </td>
              <td className="px-4 py-3 text-right tabular-nums text-gray-700">
                {doc.pageCount ?? '—'}
              </td>
              <td className="whitespace-nowrap px-4 py-3 text-gray-500">
                <time dateTime={doc.uploadedAt}>{formatDateTime(doc.uploadedAt)}</time>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

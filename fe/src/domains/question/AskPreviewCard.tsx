/** 로그인하면 보낼 질문을 다시 보여준다. 쓴 글이 녹화에 남지 않게 가린다 */
export function AskPreviewCard({ title, body }: { title: string; body: string }) {
  return (
    <section
      data-clarity-mask="true"
      className="flex flex-col gap-1 rounded-r6 bg-gray-100 p-4 wrap-anywhere"
    >
      <p className="text-caption-1 font-medium text-gray-700">보낼 질문</p>
      <h2 className="text-body-1 font-semibold text-gray-900">{title}</h2>
      <p className="line-clamp-2 text-body-2 font-normal text-gray-800">{body}</p>
    </section>
  );
}

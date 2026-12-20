package com.chainlock.service;

import com.chainlock.db.*;
import com.chainlock.model.*;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.List;

public final class ReportService {
    private final Database db;
    private final CustodyService custody;
    public ReportService(Database db, CustodyService custody) { this.db=db; this.custody=custody; }
    /** Creates a new file only. Existing evidence, reports and databases are never overwritten. */
    public void export(long caseId, Path output, String actor) throws Exception {
        var c=new CaseDao(db).find(caseId).orElseThrow(()->new IOException("Case not found."));
        var files=new EvidenceDao(db).list(caseId);
        var events=new EventDao(db).list(caseId);
        var findings=new FindingDao(db).list(caseId);
        var chain=new CustodyDao(db).list(caseId);
        var verification=custody.verifyChain(caseId);
        Path target=output.toAbsolutePath().normalize();
        boolean created=false;
        try {
            try(OutputStream stream=Files.newOutputStream(target,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)) {
                created=true;
                var doc=new Document(PageSize.A4,36,36,36,36);
                PdfWriter.getInstance(doc,stream);
                doc.open();
                try {
                    var title=FontFactory.getFont(FontFactory.HELVETICA_BOLD,20);
                    var heading=FontFactory.getFont(FontFactory.HELVETICA_BOLD,13);
                    var mono=FontFactory.getFont(FontFactory.COURIER,9);
                    doc.add(new Paragraph("ChainLock | Case report",title));
                    doc.add(new Paragraph(c.name()));
                    doc.add(new Paragraph("Investigator: "+c.investigator()+" | Created: "+c.createdAt()));
                    doc.add(new Paragraph("Generated: "+Instant.now()));
                    doc.add(new Paragraph(c.description()));
                    doc.add(new Paragraph("Custody status: "+verification.status()+
                        (verification.firstBadIndex()==0?"":" at link "+verification.firstBadIndex()),heading));
                    doc.add(new Paragraph("Evidence",heading));
                    var table=new PdfPTable(new float[]{2,1,4}); table.setWidthPercentage(100);
                    for(String h:List.of("File","Size","SHA-256")) table.addCell(h);
                    for(var f:files) {
                        table.addCell(f.fileName()); table.addCell(Long.toString(f.size())+" B");
                        table.addCell(new Phrase(f.sha256(),mono));
                    }
                    doc.add(table);
                    for(var f:files) {
                        var review=new EvidenceDao(db).review(caseId,f.id());
                        if(!review.note().isBlank()) doc.add(new Paragraph(f.fileName()+" note: "+review.note()));
                    }
                    doc.add(new Paragraph("Key event timeline",heading));
                    Set<Long> related=new HashSet<>();
                    findings.forEach(f->related.addAll(f.relatedEventIds()));
                    for(var e:events) if(related.contains(e.id())) {
                        doc.add(new Paragraph(e.timestamp()+" | "+e.eventId()+" | "+e.username()+
                            (e.iocFlag()?" | IOC":"")+(e.note().isBlank()?"":" | Note: "+e.note())));
                    }
                    doc.add(new Paragraph("Findings",heading));
                    for(var f:findings.stream().sorted(Comparator.comparing(Finding::severity).reversed()).toList())
                        doc.add(new Paragraph(f.severity()+" | "+f.title()+" — "+f.summary()));
                    doc.add(new Paragraph("Custody log",heading));
                    for(var e:chain) doc.add(new Paragraph(e.action()+" | "+e.actor()+" | "+
                        Objects.toString(e.timestamp(),"Invalid timestamp")+" | "+e.entryHash(),mono));
                    doc.add(new Paragraph("Conclusion",heading));
                    long high=findings.stream().filter(f->f.severity()==Severity.HIGH || f.severity()==Severity.CRITICAL).count();
                    doc.add(new Paragraph(high+" high or critical findings were identified. Review the underlying evidence and custody status before drawing conclusions."));
                    doc.add(new Paragraph("Rule-based findings are investigative leads. This report is unsigned."));
                } finally { doc.close(); }
            }
            custody.record(caseId,null,"EXPORTED",actor);
        } catch(Exception e) {
            if(created) try { Files.deleteIfExists(target); } catch(IOException cleanup) { e.addSuppressed(cleanup); }
            throw e;
        }
    }
}

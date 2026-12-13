package com.gmmapowell.bloggerindexer;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.zinutils.exceptions.CantHappenException;

import com.gmmapowell.bloggerindexer.Index.NumberedLine;

public class PostInfo {
	public static class ValueNumberedLine extends NumberedLine {
		private final String value;
		private final boolean fromFile;

		public ValueNumberedLine(String value, Integer number, String line, boolean fromFile) {
			super(number, line);
			this.value = value;
			this.fromFile = fromFile;
		}
	}

	public final Project proj;
	public final String id;

	private Map<String, ValueNumberedLine> fields = new LinkedHashMap<>();
	private Integer lastLine;
	
	public PostInfo(Project proj, Integer number, String id) {
		this.proj = proj;
		this.lastLine = number;
		this.id = id;
	}

	public void setField(String field, Integer lineNum, String line, String value) {
		if (lineNum != null) {
			lastLine = lineNum;
		}
		if (fields.containsKey(field)) {
			if (lineNum != null) {
				throw new CantHappenException("duplicate field " + field);
			}
			fields.get(field).line = line;
		} else {
			if (lineNum == null) {
				fields.put(field, new ValueNumberedLine(value, lastLine, line, false));
			} else {
				fields.put(field, new ValueNumberedLine(value, lineNum, line, true));
			}
		}
	}
	
	public boolean willDelete(Integer fromLine) {
		boolean deleteMe = false;
		for (ValueNumberedLine nl : fields.values()) {
			if (fromLine == null || nl.number == fromLine) {
				deleteMe |= nl.fromFile;
			}
		}
		return deleteMe;
	}
	
	public void showFields(Writer iw, Integer fromLine) throws IOException {
		for (ValueNumberedLine nl : fields.values()) {
			if (fromLine == null || nl.number == fromLine) {
				iw.write(nl.line);
				iw.write("\n");
			}
		}
	}
	
	public String projectName() {
		return this.proj.name;
	}

	public Iterable<FieldInfo> fields() {
		List<FieldInfo> fs = new ArrayList<>();
		for (Entry<String, ValueNumberedLine> e : fields.entrySet()) {
			fs.add(new FieldInfo(e.getKey(), e.getValue().value));
		}
		return fs;
	}

}
